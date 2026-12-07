#!/bin/sh
set -eu
[ "$(id -u)" -eq 0 ] || { echo "Chạy bằng sudo."; exit 1; }
if [ -f /etc/systemd/system/remote-timer-lock-update.path ]; then
    systemctl disable --now remote-timer-lock-update.path
    systemctl stop remote-timer-lock-update.service
    rm -f /etc/systemd/system/remote-timer-lock-update.path /etc/systemd/system/remote-timer-lock-update.service
fi
if [ -f /etc/systemd/system/remote-timer-lock.service ]; then
    systemctl disable --now remote-timer-lock.service
    rm -f /etc/systemd/system/remote-timer-lock.service
    systemctl daemon-reload
fi
rm -f /opt/remote-timer-lock/server.py /opt/remote-timer-lock/controller.py /opt/remote-timer-lock/devices.py \
    /opt/remote-timer-lock/web/index.html \
    /opt/remote-timer-lock/web/app.js /opt/remote-timer-lock/web/style.css
if [ -d /opt/remote-timer-lock/releases ]; then
    rm -rf /opt/remote-timer-lock/releases
    rm -f /opt/remote-timer-lock/current
fi
rm -f /opt/remote-timer-lock-updater/server-update.py /opt/remote-timer-lock-updater/updates.py \
    /opt/remote-timer-lock-updater/VERSION
rmdir /opt/remote-timer-lock/web /opt/remote-timer-lock 2>/dev/null || true
echo "Đã giữ cấu hình, bộ đếm lệnh và cấu hình Tailscale Serve."
