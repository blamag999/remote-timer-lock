import socket
import struct
import argparse
import json
import threading
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from ipaddress import IPv4Address, IPv4Network
from pathlib import Path
from urllib.parse import parse_qs, urlsplit

from controller import Controller
from devices import DeviceRegistry, mac
from updates import Updates

PRIVATE_LAN = tuple(IPv4Network(cidr) for cidr in ("10.0.0.0/8", "172.16.0.0/12", "192.168.0.0/16"))


def validate_device_bind(value):
    address = IPv4Address(value)
    if str(address) != value or (value != "127.0.0.1" and not any(address in net for net in PRIVATE_LAN)):
        raise ValueError("Use 127.0.0.1 or an explicit private LAN IPv4 address")
    return value


# Legacy unicast mDNS queries for our fixed DNS-SD instance, on the device interface only.
SERVICE = b'\x0aTimer-Lock\x0a_timerlock\x04_tcp\x05local\x00'
QUESTION = SERVICE + struct.pack('!HH', 33, 1)


def mdns_answer(data, address, port):
    if len(data) != 12 + len(QUESTION) or data[2:] != b'\0\0\0\1' + bytes(6) + QUESTION:
        return None
    host = b'\x0atimer-lock\x05local\0'
    srv = struct.pack('!HHH', 0, 0, port) + host
    return (data[:2] + struct.pack('!5H', 0x8400, 1, 1, 0, 1) + QUESTION +
            b'\xc0\x0c' + struct.pack('!HHIH', 33, 1, 10, len(srv)) + srv +
            host + struct.pack('!HHIH', 1, 1, 10, 4) + socket.inet_aton(address))


def advertise(address, port, stop):
    try:
        with socket.socket(socket.AF_INET, socket.SOCK_DGRAM) as sock:
            sock.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
            sock.bind(('', 5353))
            sock.setsockopt(socket.IPPROTO_IP, socket.IP_ADD_MEMBERSHIP,
                            socket.inet_aton('224.0.0.251') + socket.inet_aton(address))
            sock.setsockopt(socket.IPPROTO_IP, socket.IP_MULTICAST_IF, socket.inet_aton(address))
            sock.setsockopt(socket.IPPROTO_IP, socket.IP_TTL, 255)
            sock.settimeout(1)
            while not stop.is_set():
                try:
                    data, peer = sock.recvfrom(512)
                except socket.timeout:
                    continue
                reply = mdns_answer(data, address, port)
                if reply and peer[1] > 1024 and peer[1] != 5353 and any(IPv4Address(peer[0]) in n for n in PRIVATE_LAN):
                    sock.sendto(reply, peer)
    except OSError as exc:
        print("mDNS unavailable:", exc, flush=True)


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
        self.send_header("Connection", "close")
        self.close_connection = True
        self.send_header("Cache-Control", "no-store")
        self.send_header("X-Content-Type-Options", "nosniff")
        self.send_header("Content-Security-Policy",
                         "default-src 'self'; base-uri 'none'; frame-ancestors 'none'; form-action 'none'")
        if getattr(self, "signed", None):
            token, ticket = self.signed
            self.send_header("X-Timer-Proof", mac(token, f"reply:{ticket}:{status}:" + data.decode()))
        self.end_headers()
        self.wfile.write(data)

    def do_GET(self):
        if self.server.role != "admin":
            return self.reply(404, {"error": "not_found"})
        assets = {"/": ("index.html", "text/html"), "/app.js": ("app.js", "text/javascript"),
                  "/style.css": ("style.css", "text/css")}
        if self.path in assets:
            filename, media = assets[self.path]
            return self.reply(200, (Path(__file__).with_name("web") / filename).read_bytes(),
                              media + "; charset=utf-8")
        if self.path == "/api/update":
            updates = getattr(self.server, "updates", None)
            return self.reply(200, updates.status()) if updates else self.reply(404, {"error": "not_found"})
        if self.path == "/api/devices":
            return self.reply(200, {"devices": self.server.registry.list(),
                                    "webapp": self.server.registry.webapp_status()})
        if self.path == "/api/history":
            try:
                return self.reply(200, {"history": self.server.registry.history()})
            except OSError:
                return self.reply(503, {"error": "storage_unavailable"})
        url = urlsplit(self.path)
        if url.path == "/api/status":
            device_id = parse_qs(url.query).get("device", [""])[0]
            controller = self.server.registry.get(device_id)
            if controller is None:
                return self.reply(404, {"error": "device_not_found"})
            try:
                return self.reply(200, controller.status())
            except OSError:
                return self.reply(503, {"error": "storage_unavailable"})
        self.reply(404, {"error": "not_found"})

    def do_POST(self):
        paths = {"admin": ("/api/command", "/api/devices", "/api/device-name", "/api/device-token", "/api/device-unpair",
                           "/api/update-check", "/api/update-install", "/api/webapp", "/api/profiles", "/api/study-config", "/api/access-pins"),
                 "device": ("/api/poll", "/api/register", "/api/identify", "/api/study-cancel", "/api/study-answer", "/api/study-wallet", "/api/study-consume", "/api/study-start", "/api/study-submit", "/api/access-redeem", "/api/access-check")}
        if self.path not in paths[self.server.role]:
            return self.reply(404, {"error": "not_found"})
        if self.server.role == "admin":
            host = self.headers.get("Host", "")
            origin = self.headers.get("Origin", "")
            if not host or origin != "https://" + host:
                return self.reply(403, {"error": "invalid_origin"})
        try:
            length = int(self.headers.get("Content-Length", "0"))
            if not 0 < length <= (8388608 if self.path == "/api/profiles" and self.server.role == "admin" else 8192 if self.path in ("/api/poll", "/api/study-submit") else 2048) or self.headers.get_content_type() != "application/json":
                raise ValueError("Invalid body")
            raw = self.rfile.read(length)
            body = json.loads(raw)
            if not isinstance(body, dict):
                raise ValueError("Invalid body")
            if self.server.role == "device":
                if self.path == "/api/identify":
                    host, port = self.server.server_address
                    proof = self.server.registry.identify(body, f"http://{host}:{port}")
                    return self.reply(200 if proof else 401, proof or {})
                auth = self.headers.get("Authorization", "")
                if auth.startswith("Timer "):
                    self.signed = self.server.registry.authorize_ticket(auth, self.path, raw)
                    if not self.signed:
                        return self.reply(401, {})
                    auth = "Bearer " + self.signed[0]
                status, result = self.server.registry.device_request(
                    auth, body.get("client"), self.path == "/api/register", body,
                    self.path[5:] if self.path in ("/api/access-redeem", "/api/access-check")
                    else self.path[11:] if self.path.startswith("/api/study-") else None)
                if status == 401:
                    return self.reply(status, {"error": "unauthorized"})
                if status == 409:
                    return self.reply(status, {"error": "token_in_use"})
                if status == 412:
                    return self.reply(status, {"error": "pairing_required"})
                if getattr(self, "signed", None) and self.path in ("/api/poll", "/api/access-redeem"):
                    result = dict(result, next_ticket=self.server.registry.renew(self.signed[0]))
                return self.reply(200, result)
            if self.path == "/api/webapp":
                status, result = self.server.registry.configure_webapp(body["action"], body.get("url", ""))
                return self.reply(status, result)
            if self.path in ("/api/update-check", "/api/update-install"):
                updates = getattr(self.server, "updates", None)
                if not updates:
                    return self.reply(503, {"error": "update_unavailable"})
                code, result = updates.submit("check" if self.path == "/api/update-check" else "install")
                return self.reply(code, result)
            if self.path == "/api/devices":
                return self.reply(201, self.server.registry.create(body["name"], body.get("token", "")))
            if self.path == "/api/profiles":
                return self.reply(200, self.server.registry.profile_request(body))
            device_id = body["device"]
            if not isinstance(device_id, str):
                raise ValueError("Invalid device")
            if self.path == "/api/access-pins":
                result = self.server.registry.issue_pins(device_id, body["kind"], body.get("minutes", 0))
                return self.reply(200 if result is not None else 404, result or {})
            if self.path == "/api/study-config":
                result = self.server.registry.set_learning(device_id, body["enabled"], body.get("bank", "young"))
                return self.reply(200 if result else 404, result or {})
            if self.path == "/api/device-token":
                token = self.server.registry.token(device_id)
                return self.reply(200, {"token": token}) if token else self.reply(404, {"error": "device_not_found"})
            if self.path == "/api/device-unpair":
                device = self.server.registry.disconnect(device_id)
                return self.reply(200, device) if device else self.reply(404, {"error": "device_not_found"})
            if self.path == "/api/device-name":
                device = self.server.registry.rename(device_id, body["name"])
                return self.reply(200, device) if device else self.reply(404, {"error": "device_not_found"})
            controller = self.server.registry.get(device_id)
            if controller is None:
                return self.reply(404, {"error": "device_not_found"})
            minutes = body["minutes"]
            if type(minutes) is not int or not 0 <= minutes <= 60:
                raise ValueError("Invalid minutes")
            issued = controller.issue(minutes)
        except (ValueError, KeyError, TimeoutError) as error:
            code = str(error) if self.path == "/api/profiles" and str(error) in ("device_pending", "device_offline", "device_locked_required") else "invalid_request"
            return self.reply(400, {"error": code})
        except OSError:
            return self.reply(503, {"error": "storage_unavailable"})
        self.reply(200, {"id": issued})


def lan_addresses():
    # TX3 runs Linux. Follow only the interface that owned device_bind.
    import fcntl
    result = {}
    with socket.socket(socket.AF_INET, socket.SOCK_DGRAM) as sock:
        for _, interface in socket.if_nameindex():
            try:
                request = struct.pack("256s", interface.encode()[:15])
                address = socket.inet_ntoa(fcntl.ioctl(sock.fileno(), 0x8915, request)[20:24])
                if address != "127.0.0.1":
                    result[interface] = validate_device_bind(address)
            except (OSError, ValueError):
                continue
    return result


def current_address(configured, state):
    if configured == "127.0.0.1":
        return configured
    marker = state.with_name("device-interface.json")
    try:
        saved = json.loads(marker.read_text())
    except (OSError, ValueError):
        saved = {}
    addresses = lan_addresses()
    if isinstance(saved, dict) and saved.get("bind") == configured and isinstance(saved.get("nic"), str):
        return addresses.get(saved["nic"])
    for nic, ip in addresses.items():
        if configured == ip:
            temp = marker.with_suffix(".tmp")
            temp.write_text(json.dumps(dict(bind=configured, nic=nic)))
            temp.replace(marker)
            break
    return configured


def serve_devices(bind, port, state, registry, stop):
    while not stop.is_set():
        try:
            address = current_address(bind, state)
            if not address:
                stop.wait(15)
                continue
            with ThreadingHTTPServer((address, port), Handler) as api:
                api.role, api.registry = "device", registry
                listener = threading.Thread(target=api.serve_forever, daemon=True)
                listener.start()
                retiring = threading.Event()
                responder = None
                try:
                    if address != "127.0.0.1":
                        responder = threading.Thread(target=advertise, args=(address, port, retiring), daemon=True)
                        responder.start()
                    while not stop.wait(15):
                        if current_address(bind, state) != address:
                            break
                finally:
                    retiring.set()
                    api.shutdown()
                    listener.join()
                    if responder:
                        responder.join()
        except OSError as exc:
            print("Device API unavailable:", exc, flush=True)
            stop.wait(15)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--config", required=True, type=Path)
    parser.add_argument("--state", required=True, type=Path)
    args = parser.parse_args()
    config = json.loads(args.config.read_text(encoding="utf-8"))
    admin_port = config.get("port", 8765)
    device_port = config.get("device_port", admin_port + 1)
    device_bind = validate_device_bind(config.get("device_bind", "127.0.0.1"))
    registry = DeviceRegistry(args.state, config.get("device_token"))
    registry.load_webapp(config)
    vocabulary_url = config.get("vocabulary_url",
        "https://raw.githubusercontent.com/blamag999/remote-timer-lock/main/learning/cambridge.json")
    if vocabulary_url:
        def sync_vocabulary():
            while not stop.is_set():
                try:
                    registry.study.update(vocabulary_url)
                except (OSError, ValueError, TypeError, KeyError) as error:
                    print("Vocabulary refresh failed:", type(error).__name__, flush=True)
                stop.wait(21600)

    stop = threading.Event()
    if vocabulary_url:
        threading.Thread(target=sync_vocabulary, daemon=True).start()
    with ThreadingHTTPServer(("127.0.0.1", admin_port), Handler) as server:
        server.role = "admin"
        server.registry = registry
        server.updates = Updates(args.state)

        def maintain():
            while not stop.wait(15):
                for controller in registry.all_controllers():
                    try:
                        controller.maintain()
                    except OSError as exc:
                        print("State maintenance failed:", exc, flush=True)

        worker = threading.Thread(target=maintain, daemon=True)
        listener = threading.Thread(target=serve_devices,
            args=(device_bind, device_port, args.state, registry, stop), daemon=True)
        worker.start()
        listener.start()
        try:
            server.serve_forever()
        finally:
            stop.set()
            worker.join()
            listener.join()


if __name__ == "__main__":
    main()
