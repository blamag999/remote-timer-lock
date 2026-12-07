"""Dashboard interface to the explicitly requested systemd update worker."""

import json
import os
from pathlib import Path

UPDATER = Path("/opt/remote-timer-lock-updater")
KEY = UPDATER / "release.pem"
RESULT = UPDATER / "status.json"
VERSION = Path(__file__).with_name("VERSION").read_text(encoding="ascii").strip()


class Updates:
    def __init__(self, state):
        self.request = state.parent / "update-request"

    def status(self):
        result = {}
        try:
            result = json.loads(RESULT.read_text(encoding="utf-8"))
        except (OSError, ValueError):
            pass
        state = result.get("state", "idle") if KEY.is_file() else "disabled"
        if self.request.exists() and state != "disabled":
            state = "working"
        return {"version": VERSION, "state": state, "available": result.get("available"),
                "message": result.get("message") if state != "working" else "Đang xử lý cập nhật…"}

    def submit(self, action):
        status = self.status()
        if status["state"] == "disabled":
            return 503, status
        if status["state"] == "working" or (action == "install" and status["state"] != "available"):
            return 409, status
        temporary = self.request.with_name("." + self.request.name + "-" + os.urandom(8).hex())
        try:
            temporary.write_text(action, encoding="ascii")
            os.link(temporary, self.request)
        except FileExistsError:
            return 409, self.status()
        finally:
            temporary.unlink(missing_ok=True)
        return 202, self.status()
