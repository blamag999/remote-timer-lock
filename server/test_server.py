import contextlib
import json
import tempfile
import threading
import unittest
import urllib.error
import urllib.request
from pathlib import Path

from server import Controller, Handler, ThreadingHTTPServer


class ControllerTest(unittest.TestCase):
    def setUp(self):
        self.directory = tempfile.TemporaryDirectory()
        self.addCleanup(self.directory.cleanup)
        self.state = Path(self.directory.name) / "state.json"
        self.now = 100.0
        self.controller = Controller(self.state, lambda: self.now)
        self.session = "a" * 32

    def poll(self, applied=0, remaining=0, session=None):
        return self.controller.poll(dict(nonce="b" * 32, session=session or self.session,
                                         applied=applied, remaining=remaining))

    def test_fresh_grant_and_ack(self):
        self.assertIsNone(self.controller.issue(15))
        self.poll()
        command = self.controller.issue(15)
        self.assertEqual(self.controller.status()["state"], "pending")
        self.assertEqual(self.poll()["command"]["id"], command)
        self.assertNotIn("command", self.poll(command, 900))
        self.assertEqual(self.controller.status()["state"], "applied")
        self.now += 5
        self.assertEqual(self.controller.status()["remaining"], 895)
        self.now += 20
        self.assertFalse(self.controller.status()["online"])

    def test_expiration_and_new_session(self):
        self.poll()
        self.controller.issue(15)
        self.assertNotIn("command", self.poll(session="c" * 32))
        self.assertEqual(self.controller.status()["state"], "expired")
        self.controller.issue(60)
        self.now += 16
        self.assertNotIn("command", self.poll(session="c" * 32))

    def test_restart_drops_grant_but_preserves_lock(self):
        self.poll()
        grant = self.controller.issue(30)
        self.controller = Controller(self.state)
        self.assertNotIn("command", self.poll())
        lock = self.controller.issue(0)
        self.assertGreater(lock, grant)
        self.controller = Controller(self.state)
        self.assertEqual(self.poll(grant)["command"]["minutes"], 0)
        self.assertNotIn("command", self.poll(lock))
        self.assertEqual(self.controller.status()["state"], "applied")

    def test_http_credentials_and_validation(self):
        server = ThreadingHTTPServer(("127.0.0.1", 0), Handler)
        server.admin_token, server.device_token = "admin-test", "device-test"
        server.controller = self.controller
        thread = threading.Thread(target=server.serve_forever, daemon=True)
        thread.start()
        self.addCleanup(thread.join, 2)
        self.addCleanup(server.server_close)
        self.addCleanup(server.shutdown)

        def call(path, token, body=None):
            request = urllib.request.Request(f"http://127.0.0.1:{server.server_port}{path}",
                                             headers={"Authorization": "Bearer " + token})
            if body is not None:
                request.add_header("Content-Type", "application/json")
                request.data = json.dumps(body).encode()
            try:
                response = urllib.request.urlopen(request, timeout=3)
            except urllib.error.HTTPError as exc:
                response = exc
            with contextlib.closing(response):
                return response.code, response.read()

        self.assertEqual(call("/", "")[0], 200)
        self.assertEqual(call("/api/status", "device-test")[0], 401)
        self.assertEqual(call("/api/command", "device-test", {"minutes": 0})[0], 401)
        self.assertEqual(call("/api/poll", "admin-test", {})[0], 401)
        self.assertEqual(call("/api/command", "admin-test", {"minutes": True})[0], 400)
        self.assertEqual(call("/api/command", "admin-test", {"minutes": 1441})[0], 400)
        self.assertEqual(call("/api/command", "admin-test", {"minutes": 30})[0], 409)
        self.assertEqual(call("/api/poll", "device-test",
                              dict(nonce="b" * 32, session=self.session, applied=0, remaining=0))[0], 200)
        self.assertEqual(call("/api/command", "admin-test", {"minutes": 30})[0], 200)
        code, data = call("/api/poll", "device-test",
                          dict(nonce="c" * 32, session=self.session, applied=0, remaining=0))
        self.assertEqual(code, 200)
        self.assertEqual(json.loads(data)["nonce"], "c" * 32)
        self.assertEqual(json.loads(data)["command"]["minutes"], 30)


if __name__ == "__main__":
    unittest.main()
