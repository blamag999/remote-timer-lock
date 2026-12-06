import argparse
import hmac
import json
import os
import re
import tempfile
import threading
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

ONLINE_SECONDS = 18
GRANT_SECONDS = 15
TOKEN = re.compile(r"[A-Za-z0-9_-]{32,128}")
NONCE = re.compile(r"[a-f0-9]{32}")


class Controller:
    def __init__(self, state_path, clock=time.monotonic):
        self.path = state_path
        self.clock = clock
        self.lock = threading.Lock()
        saved = json.loads(state_path.read_text()) if state_path.exists() else {"sequence": 0}
        self.sequence = saved["sequence"]
        if type(self.sequence) is not int or not 0 <= self.sequence < 2**63 - 1:
            raise ValueError("Invalid sequence")
        self.command = (dict(id=self.sequence, minutes=0, session=None, expires=float("inf"))
                        if saved.get("lock_pending") else None)
        self.report = None

    def issue(self, minutes):
        with self.lock:
            now = self.clock()
            online = self.report is not None and now - self.report["seen"] < ONLINE_SECONDS
            if minutes and not online:
                return None
            sequence = self.sequence + 1
            temp = None
            try:
                with tempfile.NamedTemporaryFile(mode="w", dir=self.path.parent, delete=False) as file:
                    temp = Path(file.name)
                    json.dump({"sequence": sequence, "lock_pending": not minutes}, file)
                    file.flush()
                    os.fsync(file.fileno())
                os.replace(temp, self.path)
            finally:
                if temp is not None:
                    temp.unlink(missing_ok=True)
            self.sequence = sequence
            self.command = None
            if os.name == "posix":
                directory = os.open(self.path.parent, os.O_RDONLY | os.O_DIRECTORY)
                try:
                    os.fsync(directory)
                finally:
                    os.close(directory)
            self.command = dict(id=sequence, minutes=minutes,
                                session=self.report["session"] if minutes else None,
                                expires=now + GRANT_SECONDS if minutes else float("inf"))
            return sequence

    def poll(self, body):
        session, nonce = body["session"], body["nonce"]
        applied, remaining = body["applied"], body["remaining"]
        if (not isinstance(session, str) or not NONCE.fullmatch(session)
                or not isinstance(nonce, str) or not NONCE.fullmatch(nonce)
                or type(applied) is not int or not 0 <= applied < 2**63
                or type(remaining) is not int or not 0 <= remaining <= 1440 * 60):
            raise ValueError("Invalid poll")
        with self.lock:
            now = self.clock()
            self.report = dict(session=session, applied=applied, remaining=remaining, seen=now)
            result = {"nonce": nonce}
            cmd = self.command
            if (cmd and cmd["id"] > applied and cmd["expires"] > now
                    and (cmd["session"] is None or cmd["session"] == session)):
                result["command"] = {key: cmd[key] for key in ("id", "minutes")}
                if cmd["minutes"]:
                    result["command"]["valid_ms"] = int((cmd["expires"] - now) * 1000)
            return result

    def status(self):
        with self.lock:
            now = self.clock()
            report, cmd = self.report, self.command
            online = report is not None and now - report["seen"] < ONLINE_SECONDS
            state = "none"
            if cmd:
                if (report and report["applied"] == cmd["id"]
                        and (cmd["session"] is None or cmd["session"] == report["session"])):
                    state = "applied"
                elif now >= cmd["expires"] or (cmd["session"] and report["session"] != cmd["session"]):
                    state = "expired"
                else:
                    state = "pending"
            return dict(online=online, remaining=max(0, report["remaining"] - int(now - report["seen"]))
                        if online else None, command=cmd["id"] if cmd else None, state=state)


class Handler(BaseHTTPRequestHandler):
    def setup(self):
        super().setup()
        self.connection.settimeout(8)

    def log_message(self, fmt, *args):
        pass

    def reply(self, status, value, media="application/json; charset=utf-8"):
        data = value if isinstance(value, bytes) else json.dumps(value).encode()
        self.send_response(status)
        self.send_header("Content-Type", media)
        self.send_header("Content-Length", str(len(data)))
        self.send_header("Cache-Control", "no-store")
        self.send_header("X-Content-Type-Options", "nosniff")
        self.send_header("Content-Security-Policy",
                         "default-src 'self'; base-uri 'none'; frame-ancestors 'none'; form-action 'none'")
        self.end_headers()
        self.wfile.write(data)

    def authorized(self, token):
        supplied = self.headers.get("Authorization", "").encode("utf-8")
        return hmac.compare_digest(supplied, ("Bearer " + token).encode())

    def do_GET(self):
        assets = {"/": ("index.html", "text/html"), "/app.js": ("app.js", "text/javascript"),
                  "/style.css": ("style.css", "text/css")}
        if self.path in assets:
            filename, media = assets[self.path]
            return self.reply(200, (Path(__file__).with_name("web") / filename).read_bytes(),
                              media + "; charset=utf-8")
        if self.path == "/api/status":
            if not self.authorized(self.server.admin_token):
                return self.reply(401, {"error": "unauthorized"})
            return self.reply(200, self.server.controller.status())
        self.reply(404, {"error": "not_found"})

    def do_POST(self):
        tokens = {"/api/command": self.server.admin_token, "/api/poll": self.server.device_token}
        if self.path not in tokens:
            return self.reply(404, {"error": "not_found"})
        if not self.authorized(tokens[self.path]):
            return self.reply(401, {"error": "unauthorized"})
        try:
            length = int(self.headers.get("Content-Length", "0"))
            if not 0 < length <= 2048 or self.headers.get_content_type() != "application/json":
                raise ValueError("Invalid body")
            body = json.loads(self.rfile.read(length))
            if not isinstance(body, dict):
                raise ValueError("Invalid body")
            if self.path == "/api/poll":
                return self.reply(200, self.server.controller.poll(body))
            minutes = body["minutes"]
            if type(minutes) is not int or not 0 <= minutes <= 1440:
                raise ValueError("Invalid minutes")
            issued = self.server.controller.issue(minutes)
        except (ValueError, KeyError, TimeoutError):
            return self.reply(400, {"error": "invalid_request"})
        except OSError:
            return self.reply(503, {"error": "storage_unavailable"})
        if issued is None:
            return self.reply(409, {"error": "device_offline"})
        self.reply(200, {"id": issued})


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--config", required=True, type=Path)
    parser.add_argument("--state", required=True, type=Path)
    args = parser.parse_args()
    config = json.loads(args.config.read_text(encoding="utf-8"))
    admin, device = config["admin_token"], config["device_token"]
    if not TOKEN.fullmatch(admin) or not TOKEN.fullmatch(device) or admin == device:
        raise SystemExit("Set two distinct random tokens")
    with ThreadingHTTPServer(("127.0.0.1", config.get("port", 8765)), Handler) as server:
        server.admin_token, server.device_token = admin, device
        server.controller = Controller(args.state)
        server.serve_forever()


if __name__ == "__main__":
    main()
