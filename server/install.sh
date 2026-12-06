#!/bin/sh
set -eu
[ "$(id -u)" -eq 0 ] || { echo "Chạy bằng sudo."; exit 1; }
source_dir=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
config=/etc/remote-timer-lock/config.json
install -d -m 0700 /etc/remote-timer-lock
if [ ! -e "$config" ]; then
    umask 077
    python3 - "$config" "${RTL_PORT:-8765}" "${RTL_DEVICE_PORT:-}" <<'PY'
import json
import os
import sys
from pathlib import Path

path = Path(sys.argv[1])
port = int(sys.argv[2])
device_port = int(sys.argv[3]) if sys.argv[3] else port + 1
if any(not 1024 <= value <= 65535 for value in (port, device_port)) or port == device_port:
    raise SystemExit("Choose two different ports between 1024 and 65535")
temp = path.with_suffix(".tmp")
temp.write_text(json.dumps(dict(
    port=port, device_port=device_port
), indent=2) + "\n")
os.replace(temp, path)
PY
fi
install -d -m 0755 /opt/remote-timer-lock/web
install -m 0644 "$source_dir/server.py" "$source_dir/controller.py" "$source_dir/devices.py" /opt/remote-timer-lock/
install -m 0644 "$source_dir/web/"* /opt/remote-timer-lock/web/
install -m 0644 "$source_dir/remote-timer-lock.service" /etc/systemd/system/remote-timer-lock.service
systemctl daemon-reload
systemctl enable remote-timer-lock.service
systemctl restart remote-timer-lock.service
systemctl is-active remote-timer-lock.service
echo "Mở web quản trị để tạo token cho từng máy tính bảng."
