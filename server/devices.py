import hashlib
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
            return 200, {"paired": True} if registering else self.controllers[key].poll(body)

    def history(self):
        with self.lock:
            devices = [(key, entry["name"], self.controllers[key]) for key, entry in self.entries.items()]
        records = [dict(row, device=key, name=name)
                   for key, name, controller in devices for row in controller.status()["history"]]
        return sorted(records, key=lambda row: row["created"], reverse=True)

    def all_controllers(self):
        with self.lock:
            return tuple(self.controllers.values())
