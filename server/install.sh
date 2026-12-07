#!/bin/sh
set -eu
[ "$(id -u)" -eq 0 ] || { echo "Chạy bằng sudo."; exit 1; }
source_dir=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
config=/etc/remote-timer-lock/config.json
install -d -m 0700 /etc/remote-timer-lock
if [ ! -e "$config" ] || [ "${RTL_DEVICE_BIND+x}" = x ]; then
    umask 077
    python3 - "$config" "${RTL_PORT:-8765}" "${RTL_DEVICE_PORT:-}" "${RTL_DEVICE_BIND:-127.0.0.1}" "$source_dir" <<'PY'
import json
import os
import socket
import sys
from pathlib import Path

sys.path.insert(0, sys.argv[5])
from server import validate_device_bind

path = Path(sys.argv[1])
data = json.loads(path.read_text(encoding="utf-8")) if path.exists() else {}
port = data.get("port", int(sys.argv[2]))
device_port = data.get("device_port", int(sys.argv[3]) if sys.argv[3] else port + 1)
if any(not 1024 <= value <= 65535 for value in (port, device_port)) or port == device_port:
    raise SystemExit("Choose two different ports between 1024 and 65535")
try:
    bind = validate_device_bind(sys.argv[4])
    with socket.socket() as probe:
        probe.bind((bind, 0))
except (ValueError, OSError) as exc:
    raise SystemExit(f"Invalid or unavailable device bind address: {exc}")
data.update(port=port, device_port=device_port, device_bind=bind)
temp = path.with_suffix(".tmp")
temp.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")
os.replace(temp, path)
PY
fi
base=/opt/remote-timer-lock
updater=/opt/remote-timer-lock-updater
install -d -m 0755 "$base/releases" "$updater"
if [ -n "${RTL_RELEASE_PUBLIC_KEY:-}" ]; then
    /usr/bin/openssl pkey -pubin -in "$RTL_RELEASE_PUBLIC_KEY" -noout
    install -m 0644 "$RTL_RELEASE_PUBLIC_KEY" "$updater/release.pem"
fi
release=$(mktemp -d "$base/releases/install.XXXXXX")
install -d -m 0755 "$release/web"
install -m 0644 "$source_dir/server.py" "$source_dir/controller.py" "$source_dir/devices.py" \
    "$source_dir/updates.py" "$source_dir/VERSION" "$release/"
install -m 0644 "$source_dir/web/"* "$release/web/"
chmod 0755 "$release"
switch=$(mktemp -d "$base/.switch.XXXXXX")
ln -s "$release" "$switch/current"
mv -Tf "$switch/current" "$base/current"
rmdir "$switch"
install -m 0644 "$source_dir/server-update.py" "$source_dir/updates.py" "$source_dir/VERSION" "$updater/"
install -m 0644 "$source_dir/remote-timer-lock.service" "$source_dir/remote-timer-lock-update.service" \
    "$source_dir/remote-timer-lock-update.path" /etc/systemd/system/
systemctl daemon-reload
systemctl enable remote-timer-lock.service
systemctl restart remote-timer-lock.service
systemctl is-active remote-timer-lock.service
systemctl enable --now remote-timer-lock-update.path
echo "Mở web quản trị để tạo token cho từng máy tính bảng."
