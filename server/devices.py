import hashlib
import hmac
import http.client
import queue
import time
import urllib.request
import urllib.error
import logging
import json
import re
import secrets
import threading

from controller import Controller, NONCE, write_atomic

TOKEN = re.compile(r"[A-Za-z0-9._-]{1,128}")
DEVICE_ID = re.compile(r"[a-f0-9]{24}")


def digest(token):
    return hashlib.sha256(token.encode("ascii")).hexdigest()


class DeviceRegistry:
    def __init__(self, previous_state, previous_token=None, clock=None):
        self.relay = None
        self.webapp_path = previous_state.with_name("webapp.json")
        self.webapp_lock = threading.Lock()
        self.webapp_invalid = False
        self.previous_state = previous_state
        self.path = previous_state.with_name("devices.json")
        self.clock = clock
        self.lock = threading.Lock()
        self.storage_failed = False
        self.entries = {}
        if self.path.exists():
            rows = json.loads(self.path.read_text(encoding="utf-8"))
            self.entries = {entry["id"]: entry for entry in rows}
        elif previous_token:
            self.validate_token(previous_token)
            key = secrets.token_hex(12)
            self.entries[key] = dict(id=key, name="Máy tính bảng", token=digest(previous_token),
                                     token_value=previous_token, legacy=True)
            write_atomic(self.path, list(self.entries.values()))
        self.controllers = {}
        for key, entry in self.entries.items():
            if not DEVICE_ID.fullmatch(key):
                raise ValueError("Invalid device id")
            self.controllers[key] = self.make_controller(key, entry.get("legacy", False))
        self.by_digest = {entry["token"]: key for key, entry in self.entries.items()}

    def make_controller(self, key, legacy=False):
        path = self.previous_state if legacy else self.previous_state.with_name("device-" + key + ".json")
        return Controller(path, self.clock) if self.clock is not None else Controller(path)

    def validate_token(self, token):
        if not isinstance(token, str) or not TOKEN.fullmatch(token):
            raise ValueError("Invalid device token")

    def validate_name(self, name, current=None):
        if not isinstance(name, str):
            raise ValueError("Invalid name")
        name = name.strip()
        if not 1 <= len(name) <= 32 or not name.isprintable():
            raise ValueError("Invalid name")
        if any(k != current and e["name"].casefold() == name.casefold() for k, e in self.entries.items()):
            raise ValueError("Duplicate name")
        return name

    def create(self, name, token):
        self.validate_token(token)
        value = digest(token)
        with self.lock:
            name = self.validate_name(name)
            if value in self.by_digest:
                raise ValueError("Duplicate token")
            key = secrets.token_hex(12)
            while key in self.entries:
                key = secrets.token_hex(12)
            entry = dict(id=key, name=name, token=value, token_value=token)
            controller = self.make_controller(key)
            self.save([*self.entries.values(), entry])
            self.entries[key] = entry
            self.controllers[key] = controller
            self.by_digest[value] = key
            return self.public(entry)

    def rename(self, key, name):
        with self.lock:
            if key not in self.entries:
                return None
            name = self.validate_name(name, key)
            updated = dict(self.entries[key], name=name)
            self.save([updated if k == key else e for k, e in self.entries.items()])
            self.entries[key] = updated
            return self.public(updated)

    @staticmethod
    def public(entry):
        return dict(id=entry["id"], name=entry["name"], paired="client" in entry)

    def save(self, entries):
        if self.storage_failed:
            raise OSError("Device registry persistence failed; restart after checking storage")
        try:
            write_atomic(self.path, entries)
        except OSError:
            self.storage_failed = True
            raise

    def load_webapp(self, config):
        try:
            if self.webapp_path.exists():
                url = json.loads(self.webapp_path.read_text(encoding="utf-8"))["url"]
                secret = ""
            else:
                url = config.get("error_webapp")
                secret = config.get("error_secret", "")
            if url:
                self.relay = ErrorRelay(url, secret)
        except (ValueError, KeyError, OSError, TypeError):
            self.webapp_invalid = True

    def webapp_status(self):
        with self.lock:
            relay = self.relay
            if not relay:
                return {"enabled": False, "invalid": self.webapp_invalid}
            with relay.lock:
                return dict(enabled=True, suffix=relay.url.split("/")[-2][-6:],
                            signed=bool(relay.secret), last=relay.last_result,
                            pending=len(relay.pending), tested=relay.tested)

    def configure_webapp(self, action, url):
        if action not in ("save", "test", "disable") or not isinstance(url, str):
            raise ValueError("Bad action")
        if not self.webapp_lock.acquire(blocking=False):
            return 409, {"error": "busy"}
        try:
            current = self.relay
            if action == "test":
                if not current:
                    raise ValueError("Not configured")
                candidate = current
            elif action == "save":
                candidate = ErrorRelay(url.strip(), start=False)
            else:
                candidate = None
            if candidate:
                # Compatible with the deployed receiver. One unique sample per manual test.
                event = dict(device="0"*24, id=secrets.token_hex(16), platform="android",
                             version="TEST", code="network", detail=0, at=int(time.time()*1000))
                issue = candidate.send(event)
                if issue:
                    return 502, {"error": issue}
                candidate.tested = time.time()
            if action != "test":
                # Service credentials under /etc are read-only. Persist just the override
                # in the private systemd state directory, including an explicit off switch.
                write_atomic(self.webapp_path, {"url": candidate.url if candidate else ""})
                with self.lock:
                    if current:
                        current.stop()
                    self.relay = candidate
                    self.webapp_invalid = False
                    if candidate:
                        candidate.start()
            return 200, self.webapp_status()
        finally:
            self.webapp_lock.release()

    def list(self):
        with self.lock:
            return [self.public(entry) for entry in self.entries.values()]

    def get(self, key):
        with self.lock:
            return self.controllers.get(key) if isinstance(key, str) else None

    def token(self, key):
        with self.lock:
            entry = self.entries.get(key)
            return entry.get("token_value") if entry else None

    def disconnect(self, key):
        with self.lock:
            entry = self.entries.get(key)
            if entry is None:
                return None
            self.controllers[key].disconnect()
            updated = dict(entry)
            updated.pop("client", None)
            self.save([updated if k == key else e for k, e in self.entries.items()])
            self.entries[key] = updated
            return self.public(updated)

    def device_request(self, authorization, client, registering, body):
        kind, _, token = authorization.partition(" ")
        if kind != "Bearer" or not TOKEN.fullmatch(token):
            return 401, None
        if not isinstance(client, str) or not NONCE.fullmatch(client):
            raise ValueError("Invalid client id")
        with self.lock:
            key = self.by_digest.get(digest(token))
            if key is None:
                return 401, None
            entry = self.entries[key]
            existing = entry.get("client")
            if existing is not None and existing != client:
                return 409, None
            if existing is None:
                if not registering:
                    return 412, None
                updated = dict(entry, client=client)
                self.save([updated if k == key else e for k, e in self.entries.items()])
                self.entries[key] = updated
            if registering:
                return 200, {"paired": True}
            result = self.controllers[key].poll(body)
            if self.relay:
                name = entry["name"]
                if name.isascii() and digest(name) in self.by_digest:
                    name = None
                self.relay.offer(key, body, result, name=name)
                self.relay.offer_usage(key, body, self.controllers[key], name=name)
            return 200, result

    def history(self):
        with self.lock:
            devices = [(key, entry["name"], self.controllers[key]) for key, entry in self.entries.items()]
        records = [dict(row, device=key, name=name)
                   for key, name, controller in devices for row in controller.status()["history"]]
        return sorted(records, key=lambda row: row["created"], reverse=True)

    def all_controllers(self):
        with self.lock:
            return tuple(self.controllers.values())


class GoogleRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        # ContentService returns a one-time GET URL. Never resend the signed POST.
        if code not in (302, 303) or not newurl.startswith("https://script.googleusercontent.com/"):
            raise ValueError("Unexpected Web App redirect")
        return urllib.request.Request(newurl)


class ErrorRelay:
    """One volatile delivery per paired device. Clients retain unconfirmed reports."""
    codes = {"network", "pairing", "accessibility_disconnect", "overlay_attach", "overlay_resize",
             "ota_check", "ota_download", "ota_install", "process_exit", "timer_restore"}

    def __init__(self, url, secret="", *, start=True):
        if not re.fullmatch(r"https://script\.google\.com/macros/s/[A-Za-z0-9_-]+/exec", url) or not isinstance(secret, str) or 0 < len(secret) < 32:
            raise ValueError("Invalid Web App configuration")
        self.url, self.secret = url, secret.encode()
        self.lock = threading.Lock()
        self.jobs = queue.Queue(100)
        self.pending = set()
        self.confirmed = {}
        self.dirty = {}
        self.next_usage = {}
        self.retry_at = 0
        self.failures = 0
        self.closed = threading.Event()
        self.last_result = None
        self.tested = None
        if start:
            self.start()

    def start(self):
        threading.Thread(target=self.run, daemon=True).start()

    def stop(self):
        self.closed.set()
        try:
            self.jobs.put_nowait(None)
        except queue.Full:
            pass

    def offer(self, device, body, result, *, name=None):
        event = body.get("diagnostic")
        if not isinstance(event, dict):
            return
        uid, code, at, detail = (event.get(k) for k in ("id", "code", "at", "detail"))
        if not (isinstance(uid, str) and NONCE.fullmatch(uid) and isinstance(code, str)
                and code in self.codes and type(at) is int and 0 < at < 10**13
                and type(detail) is int and -100 <= detail <= 65535):
            return
        if code == "network":
            result["diagnostic_ack"] = uid
            return
        context = {k: event[k] for k in ("interactive", "running", "service") if type(event.get(k)) is bool}
        if type(event.get("os")) is int and 0 < event["os"] < 1000000:
            context["os"] = event["os"]
        with self.lock:
            if self.confirmed.get(device) == uid:
                result["diagnostic_ack"] = uid
            elif device not in self.pending and not self.jobs.full() and time.monotonic() >= self.retry_at:
                self.pending.add(device)
                self.jobs.put_nowait(dict(context, device=device, id=uid, code=code, at=at, detail=detail,
                                           platform=body.get("platform", "android"), **({"name": name} if name else {}),
                                           version=body.get("client_version") or body.get("apk_version") or "unknown"))

    def offer_usage(self, device, body, controller, *, name=None):
        # Keep only run identifiers while offline. Re-read cumulative totals on retry.
        with self.lock:
            runs = self.dirty.setdefault(device, {})
            for _, run, _, _, _ in body.get("usage_samples", []):
                runs[run] = True
            while len(runs) > 100:
                del runs[next(iter(runs))]
            now = time.monotonic()
            if device in self.pending or self.jobs.full() or now < self.retry_at:
                return
            if (body["stage"] == "running" and not body.get("paused") and len(runs) == 1
                    and now < self.next_usage.get(device, 0)):
                return
            while runs:
                run = next(iter(runs))
                snapshot = controller.usage_snapshot(run)
                del runs[run]
                if not snapshot:
                    continue
                self.pending.add(device)
                self.next_usage[device] = now + 120
                self.jobs.put_nowait(dict(snapshot, id=run, device=device, code="usage",
                    platform=body.get("platform", "android"), **({"name": name} if name else {}),
                    version=body.get("client_version") or body.get("apk_version") or "unknown"))
                break

    def deliver(self, event):
        payload = json.dumps(dict(event, sent=int(time.time())), separators=(",", ":"))
        envelope = {"payload": payload}
        if self.secret:
            envelope["signature"] = hmac.new(self.secret, payload.encode(), "sha256").hexdigest()
        data = json.dumps(envelope).encode()
        request = urllib.request.Request(self.url, data, {"Content-Type": "application/json"})
        with urllib.request.build_opener(GoogleRedirect()).open(request, timeout=10) as response:
            return json.loads(response.read(512)) == {"ack": event["id"]}

    def send(self, event):
        try:
            return None if self.deliver(event) else "rejected"
        except urllib.error.HTTPError as exc:
            return "access" if exc.code in (401, 403) else "http_" + str(exc.code)
        except (OSError, http.client.HTTPException):
            return "network"
        except ValueError:
            return "response"

    def run(self):
        while not self.closed.is_set():
            event = self.jobs.get()
            if event is None or self.closed.wait(max(0, self.retry_at - time.monotonic())):
                self.jobs.task_done()
                return
            device = event["device"]
            issue = self.send(event)
            ok = issue is None
            with self.lock:
                self.last_result = dict(at=time.time(), kind=event["code"], error=issue)
                self.pending.discard(device)
                if ok:
                    if event["code"] != "usage":
                        self.confirmed[device] = event["id"]
                    self.failures = 0
                else:
                    if event["code"] == "usage":
                        self.dirty[device][event["id"]] = True
                    self.failures = min(6, self.failures + 1)
                    self.retry_at = time.monotonic() + 5 * 2**self.failures
                    if self.failures == 1:
                        logging.warning("Google Web App unavailable or acknowledgement invalid")
            self.jobs.task_done()
            del event
