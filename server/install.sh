#!/bin/sh
set -eu
[ "$(id -u)" -eq 0 ] || { echo "Chạy bằng sudo."; exit 1; }
source_dir=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
config=/etc/remote-timer-lock/config.json
install -d -m 0700 /etc/remote-timer-lock
if [ ! -e "$config" ]; then
    umask 077
    python3 - "$config" "${RTL_PORT:-8765}" <<'PY'
import json
import os
import secrets
import sys
from pathlib import Path

path = Path(sys.argv[1])
port = int(sys.argv[2])
if not 1024 <= port <= 65535:
    raise SystemExit("RTL_PORT must be between 1024 and 65535")
temp = path.with_suffix(".tmp")
temp.write_text(json.dumps(dict(
    port=port, admin_token=secrets.token_urlsafe(32), device_token=secrets.token_urlsafe(32)
), indent=2) + "\n")
os.replace(temp, path)
PY
fi
install -d -m 0755 /opt/remote-timer-lock/web
install -m 0644 "$source_dir/server.py" /opt/remote-timer-lock/server.py
install -m 0644 "$source_dir/web/"* /opt/remote-timer-lock/web/
install -m 0644 "$source_dir/remote-timer-lock.service" /etc/systemd/system/remote-timer-lock.service
systemctl daemon-reload
systemctl enable remote-timer-lock.service
systemctl restart remote-timer-lock.service
systemctl is-active remote-timer-lock.service
echo "Xem mã quản trị và token thiết bị bằng sudo cat $config"
