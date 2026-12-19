import contextlib
import json
import tempfile
import threading
import unittest
import urllib.error
import urllib.request
from pathlib import Path

from server import Controller, Handler, ThreadingHTTPServer, validate_device_bind
from devices import DeviceRegistry, ErrorRelay
from unittest.mock import patch
import secrets


class ControllerTest(unittest.TestCase):
    def test_device_bind_requires_loopback_or_private_lan_ipv4(self):
        for host in ("127.0.0.1", "192.168.0.2", "10.0.0.2", "172.31.0.2"):
            self.assertEqual(validate_device_bind(host), host)
        for host in ("0.0.0.0", "100.64.0.2", "172.32.0.2", "192.168.000.2", "example.invalid", "::1"):
            with self.assertRaises(ValueError):
                validate_device_bind(host)

    def setUp(self):
        self.directory = tempfile.TemporaryDirectory()
        self.addCleanup(self.directory.cleanup)
        self.state = Path(self.directory.name) / "state.json"
        self.now = 100.0
        self.controller = Controller(self.state, lambda: self.now)

    def payload(self, applied=0, source=0, stage="locked", remaining=0, offered=0, outcome="none"):
        return dict(nonce="b" * 32, session="a" * 32, applied=applied, source=source, stage=stage,
                    remaining=remaining, offered=offered, outcome=outcome)

    def poll(self, **options):
        return self.controller.poll(self.payload(**options))

    def test_idle_and_network_diagnostics(self):
        self.controller.poll(dict(self.payload(),interactive=False))
        self.assertIs(self.controller.status()["interactive"],False)
        self.now += 300
        self.assertFalse(self.controller.status()["check_connection"])
        with patch("devices.threading.Thread.start"):
            relay = ErrorRelay("https://script.google.com/macros/s/TEST_ONLY/exec")
        event = dict(id=secrets.token_hex(16),code="network",detail=0,at=123)
        for platform in ("windows","android"):
            result = {}
            relay.offer(platform,dict(platform=platform,diagnostic=event),result)
            self.assertEqual(result["diagnostic_ack"],event["id"])
            self.assertTrue(relay.jobs.empty())

    def test_webapp_without_secret(self):
        import io
        url = "https://script.google.com/macros/s/TEST_ONLY/exec"
        with patch("devices.threading.Thread.start"):
            relay = ErrorRelay(url)
            with self.assertRaises(ValueError):
                ErrorRelay(url, "short")
        with patch("devices.urllib.request.build_opener") as opener:
            for code in ("network", "usage"):
                event = dict(id=secrets.token_hex(16), code=code)
                request = opener.return_value.open
                request.return_value = io.BytesIO(json.dumps({"ack": event["id"]}).encode())
                self.assertTrue(relay.deliver(event))
                data = json.loads(request.call_args.args[0].data)
                self.assertEqual(set(data), {"payload"})
                self.assertEqual(json.loads(data["payload"])["code"], code)

    def test_error_signature_and_receipt(self):
        import hmac
        import io
        secret = secrets.token_hex(32)
        with patch("devices.threading.Thread.start"):
            relay = ErrorRelay("https://script.google.com/macros/s/TEST_ONLY/exec", secret)
        event = dict(id=secrets.token_hex(16), code="network")
        with patch("devices.urllib.request.build_opener") as opener:
            request = opener.return_value.open
            request.side_effect = [io.BytesIO(json.dumps({"ack": event["id"]}).encode()),
                                   io.BytesIO(b'{"ack":"wrong"}')]
            self.assertTrue(relay.deliver(event))
            envelope = json.loads(request.call_args.args[0].data)
            self.assertEqual(envelope["signature"], hmac.new(
                secret.encode(), envelope["payload"].encode(), "sha256").hexdigest())
            self.assertFalse(relay.deliver(event))

    def test_error_relay_requires_receipt_and_never_persists_payload(self):
        token = secrets.token_hex(16)
        registry = DeviceRegistry(self.state, token)
        client = secrets.token_hex(16)
        auth = "Bearer " + token
        registry.device_request(auth, client, True, {})
        event = dict(id=secrets.token_hex(16), code="overlay_attach", detail=0, at=123456789,
                     ignored="do not forward")
        body = dict(self.payload(), diagnostic=event)
        def poll():
            return registry.device_request(auth, client, False, body)[1]
        self.assertNotIn("diagnostic_ack", poll())
        relay = ErrorRelay("https://script.google.com/macros/s/TEST_ONLY/exec", secrets.token_hex(32))
        registry.relay = relay
        with patch.object(relay, "deliver", side_effect=[TimeoutError(), True]) as send:
            self.assertNotIn("diagnostic_ack", poll())
            relay.jobs.join()
            self.assertNotIn("diagnostic_ack", poll())
            self.assertEqual(send.call_count, 1)
            relay.retry_at = 0
            self.assertNotIn("diagnostic_ack", poll())
            relay.jobs.join()
            self.assertEqual(poll()["diagnostic_ack"], event["id"])
            self.assertEqual(send.call_count, 2)
            self.assertNotIn("ignored", send.call_args.args[0])
            event["code"] = "arbitrary"
            self.assertNotIn("diagnostic_ack", poll())
        registry.get(next(iter(registry.entries))).issue(1)
        for path in self.state.parent.glob("*.json"):
            self.assertNotIn(event["id"], path.read_text())

    def test_device_metadata_and_online_window(self):
        self.poll()
        self.assertIsNone(self.controller.status()["poll_seconds"])
        self.now += 120
        self.assertTrue(self.controller.status()["online"])
        self.controller.poll(dict(self.payload(), poll_seconds=30, apk_version="2.1.0"))
        seen = self.now
        self.now += 69
        self.assertTrue(self.controller.status()["online"])
        self.now += 1
        status = self.controller.status()
        self.assertFalse(status["online"])
        self.assertEqual((status["poll_seconds"], status["apk_version"], status["last_seen"]),
                         (30, "2.1.0", seen))
        for invalid in (0, 121, True, "30"):
            with self.assertRaises(ValueError):
                self.controller.poll(dict(self.payload(), poll_seconds=invalid))

    def test_paused_countdown_holds_last_reported_time(self):
        report = self.payload(stage="running", remaining=90)
        self.controller.poll(dict(report, paused=True))
        self.now += 20
        status = self.controller.status()
        self.assertEqual((status["remaining"], status["paused"]), (90, True))
        self.controller.poll(dict(report, paused=False))
        self.now += 10
        status = self.controller.status()
        self.assertEqual((status["remaining"], status["paused"]), (80, False))
        self.controller.poll(report)
        self.now += 5
        self.assertEqual(self.controller.status()["remaining"], 85)
        with self.assertRaises(ValueError):
            self.controller.poll(dict(self.payload(), paused=True))

    def test_access_pin_batch_is_persistent_single_use_and_independent_of_poll(self):
        token = "test-device"
        legacy = self.controller.issue(15)
        self.assertNotIn("command", self.controller.poll(dict(self.payload(), pin_mode=True)))
        self.assertEqual(self.poll()["command"]["id"], legacy)
        pins = self.controller.issue_pins("timed", 30, token)["codes"]
        self.assertEqual(len(set(pins)), 3)
        self.now += 31 * 86400
        self.controller = Controller(self.state, lambda: self.now)
        request = {"pin": pins[0], "request_id": "c" * 32}
        self.assertEqual(self.controller.redeem_pin(request, "another-device"), {"error": "invalid_pin"})
        accepted = self.controller.redeem_pin(request, token)
        self.assertEqual((accepted["kind"], accepted["minutes"]), ("timed", 30))
        self.controller = Controller(self.state, lambda: self.now)
        self.assertEqual(self.controller.redeem_pin(request, token), accepted)
        self.assertEqual(self.controller.redeem_pin(dict(request, request_id="d" * 32), token),
                         {"error": "invalid_pin"})
        self.assertNotIn("command", self.controller.poll(dict(self.payload(), pin_mode=True)))
        lock = self.controller.issue(0)
        self.assertEqual(self.controller.poll(dict(self.payload(), pin_mode=True))["command"]["id"], lock)
        self.assertEqual(self.controller.redeem_pin(request, token), {"error": "invalid_pin"})
        second = {"pin": pins[1], "request_id": "e" * 32}
        self.assertEqual(self.controller.redeem_pin(second, token), {"error": "lock_pending"})
        self.controller.poll(dict(self.payload(applied=lock), pin_mode=True))
        self.assertEqual(self.controller.redeem_pin(second, token)["minutes"], 30)
        self.controller.issue_pins("revoke", 0, token)
        self.assertEqual(self.controller.redeem_pin(dict(second, pin=pins[2]), token),
                         {"error": "invalid_pin"})

    def test_away_pin_records_usage_without_a_time_budget(self):
        token = "test-device"
        pin, = self.controller.issue_pins("away", 0, token)["codes"]
        accepted = self.controller.redeem_pin({"pin": pin, "request_id": "c" * 32}, token)
        self.assertEqual(accepted["kind"], "away")
        source = accepted["id"]
        run = "d" * 32
        body = dict(self.payload(applied=source, source=source, stage="running"),
                    pin_mode=True, away=True, poll_seconds=120,
                    usage_samples=[[1, run, 0, "App", source], [2, run, 60000, None, source]])
        self.assertEqual(self.controller.poll(body)["usage_ack"], 2)
        self.assertTrue(self.controller.status()["away"])
        self.assertEqual(self.controller.usage[run]["apps"]["App"], 60000)
        self.controller.poll(dict(body, away=False, stage="locked", outcome="locked"))
        self.assertFalse(self.controller.status()["away"])
        self.assertEqual(self.controller.usage[run]["apps"]["App"], 60000)

    def test_usage_budget_across_restarts_and_duplicate_batches(self):
        seq = 0
        for minutes in (5, 10):
            source = self.controller.issue(minutes)
            for part in range(2):
                run = secrets.token_hex(16)
                samples = []
                for i in range(16):
                    seq += 1
                    samples.append([seq, run, i * 60000, "A" if i < 3 else "B", source])
                body = dict(self.payload(applied=source, source=source, stage="running", remaining=1),
                            poll_seconds=60, usage_samples=samples)
                self.controller.poll(body)
                self.controller = Controller(self.state, lambda: self.now)
                self.controller.poll(body)
            entries = [item for item in self.controller.status()["usage"] if item["source"] == source]
            self.assertEqual(sum(sum(e["apps"].values()) for e in entries), minutes * 60000)
            self.assertEqual(sum(e["apps"].get("A", 0) for e in entries), 180000)

    def test_usage_switch_pause_and_relay(self):
        run = secrets.token_hex(16)
        device = secrets.token_hex(12)
        source = self.controller.issue(5)
        # Switch after 7.5s, pause after 12s. Active time stays frozen during sleep.
        points = [(0, "A"), (7500, "B"), (12000, None), (12000, "B"),
                  (15500, None), (20000, "A"), (21000, None)]
        samples = [[i, run, t, name, source] for i, (t, name) in enumerate(points, 1)]
        body = dict(self.payload(applied=source, source=source), usage_samples=samples, poll_seconds=30)
        self.controller.poll(body)
        snapshot = self.controller.usage_snapshot(run)
        self.assertEqual(dict(snapshot["apps"]), {"A": 8500, "B": 8000})
        relay = ErrorRelay("https://script.google.com/macros/s/TEST_ONLY/exec", secrets.token_hex(32))
        with patch.object(relay, "deliver", side_effect=[False, True]) as send:
            relay.offer_usage(device, body, self.controller)
            relay.jobs.join()
            relay.retry_at = 0
            relay.offer_usage(device, self.payload(), self.controller)
            relay.jobs.join()
            self.assertEqual(send.call_count, 2)
            self.assertEqual(send.call_args.args[0], dict(snapshot, id=run, device=device,
                code="usage", platform="android", version="unknown"))
            self.assertEqual(snapshot["minutes"], 5)
            self.assertNotIn(device, relay.confirmed)

    def test_usage_estimates_survive_retry_and_restart(self):
        run = "c" * 32
        def report(samples):
            return self.controller.poll(dict(self.payload(stage="running", remaining=3600),
                platform="windows", client_version="1.0.0", poll_seconds=30, usage_samples=samples))

        first = [[index + 1, run, index * 30000, "YouTube", 0] for index in range(16)]
        second = [[index + 1, run, index * 30000, "YouTube" if index < 20 else "Chrome", 0]
                  for index in range(16, 22)]
        self.assertEqual(report(first)["usage_ack"], 16)
        self.assertEqual(report(second)["usage_ack"], 22)
        self.controller = Controller(self.state, lambda: self.now)
        self.assertEqual(report(second)["usage_ack"], 22)
        self.assertEqual(self.controller.status()["usage"][0]["apps"], {"YouTube": 600000, "Chrome": 30000})
        report([[23, run, 900000, "Chrome", 0], [24, run, 930000, None, 0],
                [25, run, 960000, "Chrome", 0]])
        self.assertEqual(self.controller.status()["usage"][0]["apps"]["Chrome"], 60000)
        with self.assertRaises(ValueError):
            report([[26, run, 990000, "x" * 61, 0]])

    def test_grant_survives_restart_and_waits_for_start(self):
        command = self.controller.issue(30)
        self.assertFalse(self.controller.status()["online"])
        self.controller = Controller(self.state, lambda: self.now)
        self.now += 60
        self.assertEqual(self.poll()["command"], {"id": command, "minutes": 30, "valid_ms": 1740000})
        self.assertEqual(self.poll()["command"]["id"], command)
        self.assertNotIn("command", self.poll(applied=command, source=command, stage="waiting", offered=30))
        status = self.controller.status()
        self.assertEqual((status["stage"], status["remaining"], status["state"]), ("waiting", 0, "applied"))
        self.poll(applied=command, source=command, stage="running", remaining=1800)
        self.now += 10
        self.assertEqual(self.controller.status()["remaining"], 1790)
        self.now += 140
        self.assertFalse(self.controller.status()["online"])
        self.poll(applied=command, source=command, outcome="ended")
        self.assertEqual(self.controller.status()["history"][0]["state"], "ended")

    def test_expiry_and_retention(self):
        command = self.controller.issue(15)
        self.now += 1800
        self.controller.maintain()
        self.assertNotIn("command", self.poll())
        self.assertEqual(self.controller.status()["state"], "expired")
        self.assertEqual(self.controller.status()["history"][0]["id"], command)
        self.assertEqual(self.controller.status()["history"][0]["state"], "expired")
        self.now += 30 * 86400
        self.controller.maintain()
        self.assertEqual(json.loads(self.state.read_text())["history"], [])

    def test_lock_cancels_pending_grant_and_is_acknowledged(self):
        first = self.controller.issue(30)
        second = self.controller.issue(60)
        lock = self.controller.issue(0)
        self.assertGreater(lock, second)
        self.assertGreater(second, first)
        self.controller = Controller(self.state, lambda: self.now)
        self.now += 90000
        self.assertEqual(self.poll()["command"]["minutes"], 0)
        self.assertNotIn("command", self.poll(applied=lock))
        self.assertEqual(self.controller.status()["state"], "applied")
        self.assertEqual([row["state"] for row in self.controller.status()["history"]],
                         ["locked", "cancelled", "replaced"])

    def test_legacy_lock_and_lost_ack(self):
        self.state.write_text('{"sequence":7,"lock_pending":true}')
        self.controller = Controller(self.state, lambda: self.now)
        self.assertEqual(self.poll()["command"]["id"], 7)
        grant = self.controller.issue(15)
        self.now += 1800
        self.assertNotIn("command", self.poll())
        self.poll(applied=grant, source=grant, stage="waiting", offered=15)
        self.assertEqual(self.controller.status()["state"], "applied")

    def test_background_sync_on_start_and_rename_without_a_poll(self):
        registry = DeviceRegistry(self.state)
        key = registry.create("Tablet A", secrets.token_hex(16))["id"]
        received = threading.Event()
        names = []

        def capture(event):
            names.append(event["name"])
            received.set()
            return True

        with patch.object(ErrorRelay, "deliver", side_effect=capture):
            registry.load_webapp({"error_webapp": "https://script.google.com/macros/s/TEST_ONLY/exec"})
            try:
                self.assertTrue(received.wait(3))
                received.clear()
                registry.rename(key, "Tablet B")
                self.assertTrue(received.wait(3))
                self.assertEqual(names, ["Tablet A", "Tablet B"])
            finally:
                registry.relay.stop()

    def test_offline_sync_replays_saved_usage_without_client_or_token(self):
        registry = DeviceRegistry(self.state, clock=lambda: self.now)
        token = secrets.token_hex(16)
        key = registry.create("Tablet A", token)["id"]
        controller = registry.get(key)
        for i in range(1, 13):
            run = format(i, "032x")
            samples = [[2*i-1, run, 0, "App", 0], [2*i, run, 3000, None, 0]]
            controller.poll(dict(self.payload(), usage_samples=samples, poll_seconds=30))
        registry = DeviceRegistry(self.state)
        self.assertIsNone(registry.get(key).report)
        relay = ErrorRelay("https://script.google.com/macros/s/TEST_ONLY/exec", start=False)
        registry.relay = relay
        relay.registry = registry
        self.addCleanup(relay.stop)
        with patch.object(relay.closed, "wait", return_value=False), patch.object(
                relay, "send", side_effect=["network", None, None, None, None]) as send:
            relay.sync_pass(True)
            events = [call.args[0] for call in send.call_args_list]
            self.assertEqual([len(e["history"]) for e in events], [0, 0, 5, 5, 2])
            self.assertNotIn(token, json.dumps(events))
            self.assertNotIn(registry.entries[key]["token"], json.dumps(events))
            self.assertEqual(events[2]["history"][0]["at"], 100000)
            self.assertEqual(events[2]["history"][0]["apps"], [("App", 3000)])
            self.assertEqual(relay.progress["runs"], 12)
            self.assertEqual(relay.progress["devices"], 1)
            self.assertIsNone(relay.progress["error"])
        registry.rename(key, "Tablet B")
        self.assertTrue(relay.wake.is_set())
        with patch.object(relay.closed, "wait", return_value=False), patch.object(
                relay, "send", return_value=None) as send:
            relay.sync_pass(False)
            self.assertEqual(send.call_args.args[0]["name"], "Tablet B")
            self.assertEqual(send.call_args.args[0]["history"], [])
        self.assertEqual(registry.configure_webapp("history", "")[0], 200)
        self.assertTrue(relay.replay)
        self.assertEqual(registry.configure_webapp("sync", "")[0], 200)
        self.assertTrue(relay.replay)

    def test_webapp_override_is_verified_persistent_and_private(self):
        url = "https://script.google.com/macros/s/TEST_ONLY/exec"
        config = {"error_webapp": url, "error_secret": secrets.token_hex(32)}
        registry = DeviceRegistry(self.state)
        registry.load_webapp(config)
        original = registry.relay
        self.addCleanup(original.stop)
        for invalid in ("http://script.google.com/macros/s/test/exec", url + "?x", url + "/test",
                        "https://example.invalid/macros/s/test/exec", url.replace("/exec", "/dev")):
            with self.assertRaises(ValueError):
                registry.configure_webapp("save", invalid)
        with patch.object(ErrorRelay, "deliver", side_effect=[False, TimeoutError(), True, True]) as deliver:
            self.assertEqual(registry.configure_webapp("save", url)[0], 502)
            self.assertEqual(registry.configure_webapp("test", "")[1]["error"], "network")
            self.assertIs(registry.relay, original)
            self.assertFalse(registry.webapp_path.exists())
            status, info = registry.configure_webapp("save", "  " + url + " ")
            self.addCleanup(registry.relay.stop)
            self.assertEqual(status, 200)
            self.assertNotIn(url, json.dumps(info))
            self.assertFalse(info["signed"])
            self.assertEqual(deliver.call_args.args[0]["version"], "TEST")
            self.assertTrue(original.closed.is_set())
            self.assertEqual(registry.configure_webapp("test", "")[0], 200)
        restored = DeviceRegistry(self.state)
        restored.load_webapp(config)
        self.assertEqual(restored.relay.url, url)
        self.assertFalse(restored.relay.secret)
        self.assertEqual(restored.configure_webapp("disable", "")[0], 200)
        restored.load_webapp(config)
        self.assertIsNone(restored.relay)

    def test_interface_change(self):
        from server import current_address
        with patch("server.lan_addresses") as addresses:
            addresses.return_value = {"lan": "192.168.0.2"}
            self.assertEqual(current_address("192.168.0.2", self.state), "192.168.0.2")
            addresses.return_value = {"lan": "192.168.0.5", "vpn": "192.168.0.2"}
            self.assertEqual(current_address("192.168.0.2", self.state), "192.168.0.5")
            addresses.return_value = {"vpn": "192.168.0.2"}
            self.assertIsNone(current_address("192.168.0.2", self.state))
            self.assertEqual(current_address("127.0.0.1", self.state), "127.0.0.1")

    def test_ticket_chain(self):
        from devices import mac
        registry = DeviceRegistry(self.state)
        device = registry.create("One", "test-rotate")
        raw = b"{}"
        def sign(ticket):
            return "Timer " + ticket + "." + mac("test-rotate", "request:" + ticket + ":/api/poll:{}")
        ticket = registry.renew("test-rotate")
        self.assertTrue(registry.authorize_ticket(sign(ticket), "/api/poll", raw))
        self.assertIsNone(registry.authorize_ticket(sign(ticket), "/api/poll", raw))
        with patch("devices.time.monotonic", return_value=0):
            ticket = registry.renew("test-rotate")
        with patch("devices.time.monotonic", return_value=301):
            self.assertIsNone(registry.authorize_ticket(sign(ticket), "/api/poll", raw))
        client = "d" * 32
        registry.device_request("Bearer test-rotate", client, True, {})
        registry.rename(device["id"], "Two")
        response = registry.device_request("Bearer test-rotate", client, False, self.payload())[1]
        self.assertEqual(response["device_name"], "Two")

    def test_http_routes(self):
        registry = DeviceRegistry(self.state, clock=lambda: self.now)
        first = registry.create("Fire phòng khách", "fire-home")
        second = registry.create("Fire phòng học", "fire-study")
        def listen(role):
            server = ThreadingHTTPServer(("127.0.0.1", 0), Handler)
            server.role = role
            server.registry = registry
            thread = threading.Thread(target=server.serve_forever, daemon=True)
            thread.start()
            self.addCleanup(thread.join, 2)
            self.addCleanup(server.server_close)
            self.addCleanup(server.shutdown)
            return server

        server, device = listen("admin"), listen("device")
        host = f"127.0.0.1:{server.server_port}"

        def call(path, body=None, token="", origin="", listener=server):
            request = urllib.request.Request(f"http://127.0.0.1:{listener.server_port}{path}", headers={
                "Authorization": "Bearer " + token, "Origin": origin})
            if body is not None:
                request.add_header("Content-Type", "application/json")
                request.data = json.dumps(body).encode()
            try:
                response = urllib.request.urlopen(request, timeout=3)
            except urllib.error.HTTPError as exc:
                response = exc
            with contextlib.closing(response):
                return response.code, response.read()

        from devices import mac
        from server import QUESTION, mdns_answer
        import struct
        base = f"http://127.0.0.1:{device.server_port}"
        query = struct.pack("!6H", 7, 0, 1, 0, 0, 0) + QUESTION
        self.assertIsNone(mdns_answer(query[:-1], "127.0.0.1", device.server_port))
        reply = mdns_answer(query, "127.0.0.1", device.server_port)
        self.assertEqual(int.from_bytes(reply[66:68], "big"), device.server_port)
        self.assertNotIn(b"fire-home", reply)
        registry.create("Test LAN", "test-lan")
        nonce = secrets.token_hex(16)
        ask = dict(nonce=nonce, hint=mac("test-lan", "find:" + nonce))
        self.assertEqual(call("/api/identify", ask)[0], 404)
        self.assertEqual(call("/api/identify", dict(ask, hint="bad"), listener=device)[0], 401)
        proof = json.loads(call("/api/identify", ask, listener=device)[1])
        ticket = proof["ticket"]
        self.assertEqual(proof["proof"], mac("test-lan", f"server:{base}:{nonce}:{ticket}"))
        raw = json.dumps(dict(client=secrets.token_hex(16)))
        sig = mac("test-lan", f"request:{ticket}:/api/register:{raw}")
        req = urllib.request.Request(base + "/api/register", data=raw.encode(), headers={
            "Authorization": f"Timer {ticket}.{sig}", "Content-Type": "application/json"})
        with urllib.request.urlopen(req, timeout=3) as result:
            data = result.read().decode()
            self.assertEqual(result.headers["X-Timer-Proof"], mac("test-lan", f"reply:{ticket}:200:{data}"))
            self.assertEqual(json.loads(data)["name"], "Test LAN")
        with self.assertRaises(urllib.error.HTTPError) as replay:
            urllib.request.urlopen(req, timeout=3)
        self.assertEqual(replay.exception.code, 401)

        pin_client = secrets.token_hex(16)
        auth_origin = "https://" + host
        pin_device = registry.create("PIN test", "pin-test")
        self.assertEqual(call("/api/register", {"client": pin_client}, "pin-test", listener=device)[0], 200)
        self.assertEqual(call("/api/access-check", {"client": pin_client}, "pin-test", listener=device)[0], 200)
        self.assertEqual(call("/api/access-check", {"client": "a" * 32}, "pin-test", listener=device)[0], 409)
        self.assertEqual(call("/api/access-check", {"client": pin_client}, "pin-test")[0], 404)
        report = dict(self.payload(), client=pin_client, pin_mode=True, poll_seconds=120)
        self.assertEqual(call("/api/poll", report, "pin-test", listener=device)[0], 200)
        create_pin = dict(device=pin_device["id"], kind="timed", minutes=30)
        self.assertEqual(call("/api/access-pins", create_pin)[0], 403)
        self.assertEqual(call("/api/access-pins", create_pin, listener=device)[0], 404)
        status, body = call("/api/access-pins", create_pin, origin=auth_origin)
        self.assertEqual(status, 200)
        pins = json.loads(body)["codes"]
        redeem = dict(client=pin_client, pin=pins[0], request_id=secrets.token_hex(16))
        self.assertEqual(call("/api/access-redeem", redeem, "pin-test")[0], 404)
        self.assertEqual(call("/api/access-redeem", redeem, "bad", listener=device)[0], 401)
        status, body = call("/api/access-redeem", redeem, "pin-test", listener=device)
        self.assertEqual((status, json.loads(body)["minutes"]), (200, 30))

        self.assertEqual(call("/")[0], 200)
        self.assertEqual(call("/api/status?device=" + first["id"])[0], 200)
        command = dict(minutes=30, device=first["id"])
        self.assertEqual(call("/api/command", command, origin="https://different.invalid")[0], 403)
        self.assertEqual(call("/api/poll", self.payload())[0], 404)
        self.assertEqual(call("/api/poll", self.payload(), listener=device)[0], 401)
        self.assertEqual(call("/", listener=device)[0], 404)
        self.assertEqual(call("/api/command", {"minutes": 30}, listener=device)[0], 404)
        origin = f"https://{host}"
        create = dict(action="create", name="An")
        self.assertEqual(call("/api/profiles", create)[0], 403)
        self.assertEqual(call("/api/profiles", create, listener=device)[0], 404)
        self.assertEqual(call("/api/profiles", create, origin=origin)[0], 200)
        body = dict(action="save", url="https://script.google.com/macros/s/TEST_ONLY/exec")
        self.assertEqual(call("/api/webapp", body)[0], 403)
        self.assertEqual(call("/api/webapp", body, listener=device)[0], 404)
        self.assertEqual(call("/api/webapp", dict(action="test"), origin=origin)[0], 400)
        with patch.object(ErrorRelay, "deliver", return_value=True):
            self.assertEqual(call("/api/webapp", body, origin=origin)[0], 200)
            listing = json.loads(call("/api/devices")[1])
            self.assertTrue(listing["webapp"]["enabled"])
            self.assertNotIn(body["url"], json.dumps(listing))
            self.assertEqual(call("/api/webapp", dict(action="disable"), origin=origin)[0], 200)
        self.assertEqual(call("/api/command", dict(command, minutes=True), origin=origin)[0], 400)
        for invalid in (-1, 61, 1440, 1.5):
            self.assertEqual(call("/api/command", dict(command, minutes=invalid), origin=origin)[0], 400)
        self.assertEqual(call("/api/command", command, origin=origin)[0], 200)
        client = "e" * 32
        payload = dict(self.payload(), client=client)
        self.assertEqual(call("/api/poll", payload, token="fire-home", listener=device)[0], 412)
        self.assertEqual(call("/api/register", {"client": client}, token="fire-home", listener=device)[0], 200)
        self.assertEqual(call("/api/register", {"client": "f" * 32}, token="fire-home", listener=device)[0], 409)
        code, data = call("/api/poll", payload, token="fire-home", listener=device)
        self.assertEqual(code, 200)
        self.assertEqual(json.loads(data)["nonce"], "b" * 32)
        self.assertEqual(json.loads(data)["command"]["minutes"], 30)
        self.assertEqual(call("/api/register", {"client": "f" * 32}, token="fire-study", listener=device)[0], 200)
        other = call("/api/poll", dict(payload, client="f" * 32), token="fire-study", listener=device)
        self.assertNotIn("command", json.loads(other[1]))
        self.assertEqual(registry.get(second["id"]).status()["history"], [])
        self.assertEqual(json.loads(call("/api/history")[1])["history"][0]["name"], "Fire phòng khách")
        show = call("/api/device-token", {"device": first["id"]}, origin=origin)
        self.assertEqual(json.loads(show[1])["token"], "fire-home")
        self.assertNotIn("fire-home", call("/api/devices")[1].decode())
        self.assertEqual(call("/api/device-unpair", {"device": first["id"]}, origin=origin)[0], 200)
        self.assertEqual(call("/api/poll", payload, token="fire-home", listener=device)[0], 412)
        self.assertEqual(call("/api/register", {"client": "f" * 32}, token="fire-home", listener=device)[0], 200)
        self.assertEqual(call("/api/poll", payload, token="fire-home", listener=device)[0], 409)

    def test_device_registry_restart_and_name_limit(self):
        registry = DeviceRegistry(self.state)
        device = registry.create("A" * 32, "fire.home")
        with self.assertRaises(ValueError):
            registry.create("B" * 33, "other")
        with self.assertRaises(ValueError):
            registry.create("Other", "fire.home")
        self.assertEqual(registry.device_request("Bearer fire.home", "a" * 32, True, {})[0], 200)
        registry = DeviceRegistry(self.state)
        self.assertEqual(registry.rename(device["id"], "Phòng khách")["name"], "Phòng khách")
        self.assertEqual(registry.device_request("Bearer fire.home", "b" * 32, True, {})[0], 409)


if __name__ == "__main__":
    unittest.main()
