import json
import os
import re
import tempfile
import threading
import time
from pathlib import Path

GRANT_SECONDS = 30 * 60
HISTORY_SECONDS = 30 * 86400
ONLINE_SECONDS = 130
NONCE = re.compile(r"[a-f0-9]{32}")


def write_atomic(path, value):
    temp = None
    try:
        with tempfile.NamedTemporaryFile(mode="w", encoding="utf-8", dir=path.parent,
                                         delete=False) as file:
            temp = Path(file.name)
            json.dump(value, file)
            file.flush()
            os.fsync(file.fileno())
        os.replace(temp, path)
        if os.name == "posix":
            directory = os.open(path.parent, os.O_RDONLY | os.O_DIRECTORY)
            try:
                os.fsync(directory)
            finally:
                os.close(directory)
    finally:
        if temp is not None:
            temp.unlink(missing_ok=True)


class Controller:
    def __init__(self, path, clock=time.time):
        self.path = path
        self.clock = clock
        self.lock = threading.Lock()
        saved = json.loads(path.read_text(encoding="utf-8")) if path.exists() else {"sequence": 0}
        self.sequence = saved["sequence"]
        if type(self.sequence) is not int or not 0 <= self.sequence < 2**63 - 1:
            raise ValueError("Invalid sequence")
        self.pending = saved.get("pending")
        if self.pending is None and saved.get("lock_pending"):
            self.pending = {"id": self.sequence, "minutes": 0, "created": self.clock()}
        self.history = saved.get("history", [])
        self.last_state = saved.get("last_state", "none")
        self.report = None
        self.storage_failed = False

    def check_storage(self):
        if self.storage_failed:
            raise OSError("State persistence failed; restart after checking storage")

    def save(self):
        try:
            write_atomic(self.path, dict(sequence=self.sequence, pending=self.pending, history=self.history,
                                          last_state=self.last_state))
        except OSError:
            self.storage_failed = True
            raise

    def refresh(self, now):
        changed = False
        if self.pending and self.pending["minutes"] and now - self.pending["created"] >= GRANT_SECONDS:
            self.history_entry(self.pending["id"])["state"] = "expired"
            self.pending = None
            self.last_state = "expired"
            changed = True
        recent = [entry for entry in self.history if now - entry["created"] < HISTORY_SECONDS]
        if len(recent) != len(self.history):
            self.history = recent
            changed = True
        return changed

    def history_entry(self, command_id):
        return next((entry for entry in self.history if entry["id"] == command_id), None)

    def issue(self, minutes):
        with self.lock:
            self.check_storage()
            now = self.clock()
            self.refresh(now)
            if self.pending:
                entry = self.history_entry(self.pending["id"])
                if entry:
                    entry["state"] = "replaced" if minutes else "cancelled"
            self.sequence += 1
            self.pending = dict(id=self.sequence, minutes=minutes, created=now)
            self.history.insert(0, dict(self.pending, state="pending"))
            self.last_state = "pending"
            self.save()
            return self.sequence

    def poll(self, body):
        session, nonce = body["session"], body["nonce"]
        applied, remaining, offered = body["applied"], body["remaining"], body["offered"]
        stage, outcome, source = body["stage"], body["outcome"], body["source"]
        version, interval = body.get("apk_version"), body.get("poll_seconds")
        if (version is not None and (not isinstance(version, str) or not re.fullmatch(r"[a-zA-Z0-9.+_-]{1,32}", version))
                or interval is not None and (type(interval) is not int or not 10 <= interval <= 120)):
            raise ValueError("Invalid device metadata")
        if (not isinstance(session, str) or not NONCE.fullmatch(session)
                or not isinstance(nonce, str) or not NONCE.fullmatch(nonce)
                or type(applied) is not int or not 0 <= applied < 2**63
                or type(offered) is not int or not 0 <= offered <= 1440
                or type(remaining) is not int or not 0 <= remaining <= 1440 * 60
                or stage not in ("locked", "waiting", "running")
                or outcome not in ("none", "ended", "locked")
                or type(source) is not int or not 0 <= source <= applied):
            raise ValueError("Invalid poll")
        with self.lock:
            self.check_storage()
            now = self.clock()
            changed = self.refresh(now)
            report = dict(seen=now, stage=stage, remaining=remaining, offered=offered, apk_version=version, poll_seconds=interval)
            entry = self.history_entry(source)
            for previous in self.history:
                if previous["minutes"] and previous["id"] != source and previous["state"] in ("waiting", "running"):
                    previous["state"] = "replaced" if source else "closed"
                    changed = True
            if entry:
                state = {"waiting": "waiting", "running": "running", "locked": "closed"}[stage]
                if stage == "locked":
                    state = outcome if outcome != "none" else "closed"
                if entry["state"] not in ("replaced", "cancelled") and entry["state"] != state:
                    entry["state"] = state
                    changed = True
            if self.pending and applied == self.pending["id"]:
                delivered = self.history_entry(applied)
                if delivered and not self.pending["minutes"]:
                    delivered["state"] = "locked"
                self.pending = None
                self.last_state = "applied"
                changed = True
            elif not self.pending and self.last_state == "expired" and applied == self.sequence and entry:
                self.last_state = "applied"
                changed = True
            if changed:
                self.save()
            self.report = report
            result = {"nonce": nonce}
            cmd = self.pending
            if cmd and cmd["id"] > applied:
                result["command"] = {"id": cmd["id"], "minutes": cmd["minutes"]}
                if cmd["minutes"]:
                    result["command"]["valid_ms"] = max(1, int(
                        min(GRANT_SECONDS, GRANT_SECONDS - (now - cmd["created"])) * 1000))
            return result

    def status(self):
        with self.lock:
            self.check_storage()
            now = self.clock()
            if self.refresh(now):
                self.save()
            report = self.report
            interval = report.get("poll_seconds") if report else None
            online_window = 2 * interval + 10 if interval else ONLINE_SECONDS
            online = report is not None and now - report["seen"] < online_window
            age = max(0, int(now - report["seen"])) if report else 0
            return dict(online=online, stage=report["stage"] if online else None,
                        remaining=max(0, report["remaining"] - age) if online else None,
                        offered=report["offered"] if online else None, state=self.last_state,
                        apk_version=report.get("apk_version") if report else None,
                        poll_seconds=interval, last_seen=report["seen"] if report else None,
                        command=self.sequence or None, history=[dict(entry) for entry in self.history])

    def maintain(self):
        with self.lock:
            self.check_storage()
            if self.refresh(self.clock()):
                self.save()

    def disconnect(self):
        with self.lock:
            self.check_storage()
            for entry in self.history:
                if entry["state"] in ("pending", "waiting", "running"):
                    entry["state"] = "unpaired"
            self.pending = None
            self.report = None
            self.last_state = "none"
            self.save()
