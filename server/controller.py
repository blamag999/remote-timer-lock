import hashlib
import hmac
import json
import os
import re
import secrets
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
        self.lock = threading.RLock()
        saved = json.loads(path.read_text(encoding="utf-8")) if path.exists() else {"sequence": 0}
        self.sequence = saved["sequence"]
        if type(self.sequence) is not int or not 0 <= self.sequence < 2**63 - 1:
            raise ValueError("Invalid sequence")
        self.pending = saved.get("pending")
        if self.pending is None and saved.get("lock_pending"):
            self.pending = {"id": self.sequence, "minutes": 0, "created": self.clock()}
        self.history = saved.get("history", [])
        self.last_state = saved.get("last_state", "none")
        self.learning = saved.get("learning", {})
        self.report = None
        self.usage = saved.get("usage", {})
        self.sample_sequence = saved.get("sample_sequence", 0)
        self.last_sample = saved.get("last_sample")
        self.storage_failed = False
        self.access_codes = saved.get("access_codes", {})
        self.access_receipt = saved.get("access_receipt")
        self.pin_attempts = []
        self.pin_mode = saved.get("pin_mode", False)

    def check_storage(self):
        if self.storage_failed:
            raise OSError("State persistence failed; restart after checking storage")

    def save(self):
        try:
            write_atomic(self.path, dict(sequence=self.sequence, pending=self.pending, history=self.history,
                                          last_state=self.last_state, usage=self.usage, learning=self.learning,
                                          sample_sequence=self.sample_sequence, last_sample=self.last_sample,
                                          access_codes=self.access_codes, access_receipt=self.access_receipt,
                                          pin_mode=self.pin_mode))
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
        expired_runs = [run for run, entry in self.usage.items() if now - entry["seen"] >= HISTORY_SECONDS]
        for run in expired_runs:
            del self.usage[run]
        if expired_runs:
            changed = True
        return changed

    def history_entry(self, command_id):
        return next((entry for entry in self.history if entry["id"] == command_id), None)

    def issue(self, minutes, reason=None):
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
            if reason:
                self.history[0]["reason"] = reason
            self.last_state = "pending"
            self.save()
            return self.sequence

    @staticmethod
    def pin_digest(token, pin):
        return hmac.new(token.encode(), ("access-pin:" + pin).encode(), hashlib.sha256).hexdigest()

    def issue_pins(self, kind, minutes, token):
        with self.lock:
            self.check_storage()
            if kind == "revoke":
                self.access_codes.clear()
                self.save()
                return {"codes": []}
            if kind not in ("timed", "away") or type(minutes) is not int or not (
                    1 <= minutes <= 60 if kind == "timed" else minutes == 0):
                raise ValueError("Invalid access mode")
            count = 3 if kind == "timed" else 1
            if len(self.access_codes) + count > 30:
                return {"error": "too_many_codes"}
            codes = []
            while len(codes) < count:
                pin = f"{secrets.randbelow(1_000_000):06d}"
                digest = self.pin_digest(token, pin)
                if digest in self.access_codes or digest == (self.access_receipt or {}).get("digest"):
                    continue
                self.access_codes[digest] = {"kind": kind, "minutes": minutes}
                codes.append(pin)
            self.save()
            return {"codes": codes}

    def redeem_pin(self, body, token):
        pin, request = body.get("pin"), body.get("request_id")
        if not isinstance(pin, str) or not re.fullmatch("[0-9]{6}", pin) or not (
                isinstance(request, str) and NONCE.fullmatch(request)):
            raise ValueError("Invalid access PIN")
        digest = self.pin_digest(token, pin)
        with self.lock:
            self.check_storage()
            now = self.clock()
            previous = self.access_receipt
            if previous and previous["request"] == request and hmac.compare_digest(previous["digest"], digest):
                if previous["id"] != self.sequence:
                    return {"error": "invalid_pin"}
                return {k: previous[k] for k in ("id", "kind", "minutes")}
            self.pin_attempts = [at for at in self.pin_attempts if now - at < 60]
            if len(self.pin_attempts) >= 5:
                return {"error": "try_later"}
            grant = self.access_codes.get(digest)
            if grant is None:
                self.pin_attempts.append(now)
                return {"error": "invalid_pin"}
            if self.pending and not self.pending["minutes"]:
                return {"error": "lock_pending"}
            if self.pending:
                old_entry = self.history_entry(self.pending["id"])
                if old_entry:
                    old_entry["state"] = "replaced"
                self.pending = None
            self.sequence += 1
            self.access_receipt = dict(grant, request=request, digest=digest, id=self.sequence)
            del self.access_codes[digest]
            self.history.insert(0, dict(id=self.sequence, minutes=grant["minutes"], reason=grant["kind"],
                                        state="running", created=now))
            self.last_state = "applied"
            self.save()
            return dict(grant, id=self.sequence)

    @staticmethod
    def validate_samples(samples):
        if not isinstance(samples, list) or len(samples) > 16:
            raise ValueError("Invalid usage samples")
        for item in samples:
            if not isinstance(item, list) or len(item) != 5:
                raise ValueError("Invalid usage sample")
            seq, run, elapsed, name, source = item
            if (type(seq) is not int or not 1 <= seq < 2**63 or not isinstance(run, str)
                    or not NONCE.fullmatch(run) or type(elapsed) is not int or not 0 <= elapsed < 2**63
                    or (name is not None and (not isinstance(name, str) or not 1 <= len(name) <= 60
                                              or any(ord(char) < 32 for char in name)))
                    or type(source) is not int or not 0 <= source < 2**63):
                raise ValueError("Invalid usage sample")
        if any(first[0] >= second[0] for first, second in zip(samples, samples[1:])):
            raise ValueError("Usage samples are out of order")

    def record_samples(self, samples, interval, now):
        changed = False
        for sample in samples:
            seq, run, elapsed, name, source = sample
            if seq <= self.sample_sequence:
                continue
            previous = self.last_sample
            self.sample_sequence = seq
            changed = True
            entry = self.usage.get(run)
            if entry and (entry["source"] != source or seq <= entry.get("last_seq", 0)):
                self.last_sample = None
                continue
            self.last_sample = sample if name else None
            if name and not entry:
                entry = self.usage.setdefault(run, {"seen": now, "source": source, "apps": {}})
            if entry:
                entry["last_seq"] = seq
                entry["seen"] = now
            if not previous or not entry:
                continue
            prev_seq, prev_run, prev_time, prev_name, prev_source = previous
            distance = elapsed - prev_time
            if (prev_seq + 1 != seq or prev_run != run or prev_source != source
                    or not 0 < distance <= (2 * interval + 10) * 1000):
                continue
            apps = entry["apps"]
            if prev_name in apps or len(apps) < 100:
                duration = min(distance, interval * 1000)
                grant = self.history_entry(source) if source else None
                if grant and grant.get("reason") != "away":
                    # One grant can span several runs after a service restart.
                    used = sum(sum(item["apps"].values()) for item in self.usage.values()
                               if item["source"] == source)
                    duration = min(duration, grant["minutes"] * 60000 - used)
                if duration > 0:
                    apps[prev_name] = apps.get(prev_name, 0) + duration
        while len(self.usage) > 200:
            del self.usage[min(self.usage, key=lambda run: self.usage[run]["seen"])]
        return changed

    def poll(self, body):
        session, nonce = body["session"], body["nonce"]
        applied, remaining, offered = body["applied"], body["remaining"], body["offered"]
        stage, outcome, source = body["stage"], body["outcome"], body["source"]
        version = body.get("client_version", body.get("apk_version"))
        platform = body.get("platform", "android")
        pin_mode = platform == "android" and body.get("pin_mode") is True
        away = pin_mode and body.get("away") is True
        interval = body.get("poll_seconds")
        paused = body.get("paused", False)
        samples = body.get("usage_samples", [])
        self.validate_samples(samples)
        if platform not in ("android", "windows") or (samples and interval is None):
            raise ValueError("Invalid client report")
        if (version is not None and (not isinstance(version, str) or not re.fullmatch(r"[a-zA-Z0-9.+_-]{1,32}", version))
                or interval is not None and (type(interval) is not int or not 10 <= interval <= 120)):
            raise ValueError("Invalid device metadata")
        if (not isinstance(session, str) or not NONCE.fullmatch(session)
                or not isinstance(nonce, str) or not NONCE.fullmatch(nonce)
                or type(applied) is not int or not 0 <= applied < 2**63
                or type(offered) is not int or not 0 <= offered <= 1440
                or type(remaining) is not int or not 0 <= remaining <= 1440 * 60
                or type(paused) is not bool or (paused and (stage != "running" or remaining == 0))
                or stage not in ("locked", "waiting", "running")
                or outcome not in ("none", "ended", "locked")
                or type(source) is not int or not 0 <= source <= applied):
            raise ValueError("Invalid poll")
        with self.lock:
            self.check_storage()
            now = self.clock()
            changed = self.refresh(now)
            if self.pin_mode != pin_mode:
                self.pin_mode = pin_mode
                changed = True
            if samples:
                changed = self.record_samples(samples, interval, now) or changed
            interactive = body.get("interactive")
            report = dict(interactive=interactive if type(interactive) is bool else (False if paused else None), seen=now, stage=stage, remaining=remaining, paused=paused, offered=offered,
                          apk_version=version, poll_seconds=interval, platform=platform, pin_mode=pin_mode, away=away)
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
            if samples:
                result["usage_ack"] = self.sample_sequence
            cmd = self.pending
            if cmd and cmd["id"] > applied and (not pin_mode or not cmd["minutes"]):
                result["command"] = {"id": cmd["id"], "minutes": cmd["minutes"]}
                if cmd["minutes"]:
                    result["command"]["valid_ms"] = max(1, int(
                        min(GRANT_SECONDS, GRANT_SECONDS - (now - cmd["created"])) * 1000))
            return result

    def usage_snapshot(self, run):
        with self.lock:
            entry = self.usage.get(run)
            if entry and entry["apps"]:
                grant = self.history_entry(entry["source"])
                return dict(at=int(entry["seen"] * 1000), seq=str(entry["last_seq"]),
                            source=str(entry["source"]), minutes=grant["minutes"] if grant else 0,
                            apps=list(entry["apps"].items()))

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
            return dict(interactive=report.get("interactive") if report else None,
                        check_connection=bool(report and not online and report.get("interactive") is True
                                              and report["stage"] == "running" and age >= max(60, online_window)
                                              and age < report["remaining"]),
                        online=online, stage=report["stage"] if online else None,
                        remaining=max(0, report["remaining"] - (0 if report["paused"] else age)) if online else None,
                        paused=online and report["paused"],
                        offered=report["offered"] if online else None, state=self.last_state,
                        apk_version=report.get("apk_version") if report else None,
                        platform=report.get("platform") if report else None,
                        away=bool(report and report.get("away") and online),
                        usage=[dict(entry, apps=dict(entry["apps"])) for entry in sorted(
                            self.usage.values(), key=lambda entry: entry["seen"], reverse=True)[:20]],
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
            self.access_codes.clear()
            self.access_receipt = None
            self.pin_attempts.clear()
            self.pin_mode = False
            self.sample_sequence = 0
            self.last_sample = None
            self.last_state = "none"
            self.save()
