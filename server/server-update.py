"""Root-owned, on-demand server updater. Only signed release bundles are installed."""

import hashlib
import io
import json
import os
from pathlib import Path, PurePosixPath
import re
import subprocess
import tarfile
import tempfile
import time
from urllib.error import HTTPError
from urllib.parse import urlsplit
from urllib.request import HTTPRedirectHandler, ProxyHandler, build_opener

from updates import KEY, RESULT

BASE = Path("/opt/remote-timer-lock")
CURRENT = BASE / "current"
REQUEST = Path("/var/lib/remote-timer-lock/update-request")
RELEASE = "https://github.com/blamag999/remote-timer-lock/releases"
CATALOG = "https://api.github.com/repos/blamag999/remote-timer-lock/releases"
SERVER_TAG = re.compile(r"server-v([0-9]{1,6}\.[0-9]{1,6}\.[0-9]{1,6})")
TAG = re.compile(r"v?[0-9]{1,6}\.[0-9]{1,6}\.[0-9]{1,6}")
MAX_BUNDLE = 5 * 1024 * 1024
FILES = {"server.py", "controller.py", "devices.py", "updates.py", "VERSION",
         "web/index.html", "web/app.js", "web/style.css"}


def validate_url(url):
    parsed = urlsplit(url)
    if (parsed.scheme != "https" or parsed.username is not None or parsed.port not in (None, 443)
            or parsed.hostname not in {"github.com", "api.github.com", "release-assets.githubusercontent.com",
                                       "objects.githubusercontent.com"}):
        raise ValueError("Unexpected download host")


class ReleaseRedirects(HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        validate_url(newurl)
        return super().redirect_request(req, fp, code, msg, headers, newurl)


def fetch(url, limit):
    validate_url(url)
    with build_opener(ReleaseRedirects()).open(url, timeout=12) as source:
        data = source.read(limit + 1)
    if len(data) > limit:
        raise ValueError("Release file is too large")
    return data


def read_version(value):
    if not isinstance(value, str) or not TAG.fullmatch(value):
        raise ValueError("Invalid release version")
    return tuple(int(part) for part in value.lstrip("v").split("."))


def latest_server_release():
    releases = json.loads(fetch(CATALOG + "?per_page=50", 4 * 1024 * 1024))
    eligible = []
    for release in releases:
        tag = release.get("tag_name", "")
        match = SERVER_TAG.fullmatch(tag)
        if (match and release.get("immutable") is True and release.get("draft") is False
                and release.get("prerelease") is False):
            eligible.append((read_version(match.group(1)), tag))
    if not eligible:
        raise ValueError("No immutable server release found")
    return max(eligible)[1]


def manifest(work):
    expected_tag = latest_server_release()
    url = RELEASE + "/download/" + expected_tag + "/rtl-server.json"
    content = fetch(url, 16384)
    signature = fetch(url + ".sig", 16384)
    document, signed = work / "manifest", work / "signature"
    document.write_bytes(content)
    signed.write_bytes(signature)
    subprocess.run(["/usr/bin/openssl", "dgst", "-sha256", "-verify", str(KEY),
                    "-signature", str(signed), str(document)],
                   check=True, timeout=10, stdout=subprocess.DEVNULL)
    data = json.loads(content)
    tag = data["tag"]
    version = data["version"]
    if tag != expected_tag or tag != "server-v" + version or version.startswith("v"):
        raise ValueError("Release tag and version differ")
    read_version(version)
    if data["asset"] != "timer-lock-dashboard-v" + version + ".tar.gz":
        raise ValueError("Unexpected server asset")
    if not re.fullmatch(r"[0-9a-f]{64}", data["sha256"]):
        raise ValueError("Invalid bundle digest")
    return tag, version, data["sha256"]


def extract(bundle, target, version):
    with tarfile.open(fileobj=io.BytesIO(bundle), mode="r:gz") as archive:
        seen = set()
        total = 0
        for member in archive:
            path = PurePosixPath(member.name).as_posix()
            if member.isdir() and path == "web":
                continue
            if not member.isfile() or path not in FILES or path in seen:
                raise ValueError("Unexpected bundle entry")
            total += member.size
            if total > MAX_BUNDLE:
                raise ValueError("Unpacked bundle is too large")
            seen.add(path)
            dest = target / path
            dest.parent.mkdir(parents=True, exist_ok=True)
            data = archive.extractfile(member).read()
            dest.write_bytes(data)
            if path.endswith(".py"):
                compile(data, path, "exec")
        if seen != FILES or (target / "VERSION").read_text(encoding="ascii").strip() != version:
            raise ValueError("Incomplete or inconsistent bundle")


def status(state, message, available=None):
    with tempfile.NamedTemporaryFile(mode="w", encoding="utf-8", dir=RESULT.parent,
                                     delete=False) as temp:
        json.dump({"state": state, "message": message, "available": available}, temp)
        os.fchmod(temp.fileno(), 0o644)
    os.replace(temp.name, RESULT)


def activate(target):
    with tempfile.TemporaryDirectory(dir=BASE, prefix=".switch-") as work:
        link = Path(work) / "current"
        link.symlink_to(target)
        os.replace(link, CURRENT)


def restart_and_check(version):
    subprocess.run(["/usr/bin/systemctl", "restart", "remote-timer-lock.service"],
                   check=True, timeout=30)
    config = json.loads(Path("/etc/remote-timer-lock/config.json").read_text(encoding="utf-8"))
    url = "http://127.0.0.1:" + str(int(config.get("port", 8765)))
    local = build_opener(ProxyHandler({}))
    for _ in range(15):
        try:
            with local.open(url + "/api/update", timeout=2) as response:
                healthy_version = json.load(response)["version"]
            with local.open(url + "/api/devices", timeout=2) as response:
                if healthy_version == version and isinstance(json.load(response)["devices"], list):
                    return
        except (OSError, ValueError, KeyError):
            pass
        time.sleep(1)
    raise RuntimeError("Server health check failed")


def run(action):
    current = (CURRENT / "VERSION").read_text(encoding="ascii").strip()
    with tempfile.TemporaryDirectory(prefix="rtl-release-") as work:
        try:
            tag, version, digest = manifest(Path(work))
        except HTTPError as error:
            if action == "check" and error.code == 404:
                status("idle", "Chưa có gói cập nhật.")
                return
            raise
    if read_version(version) <= read_version(current):
        status("idle", "Đang dùng bản mới nhất.")
        return
    if action == "check":
        status("available", "Có bản cập nhật " + version + ".", version)
        return
    previous = json.loads(RESULT.read_text(encoding="utf-8"))
    if previous.get("state") != "available" or previous.get("available") != version:
        raise ValueError("Release changed. Check for updates again.")
    root = RELEASE + "/download/" + tag + "/"
    try:
        bundle = fetch(root + "timer-lock-dashboard-v" + version + ".tar.gz", MAX_BUNDLE)
    except HTTPError as error:
        if error.code != 404:
            raise
        bundle = fetch(root + "rtl-server.tar.gz", MAX_BUNDLE)
    if hashlib.sha256(bundle).hexdigest() != digest:
        raise ValueError("Unexpected package digest")
    target = Path(tempfile.mkdtemp(dir=BASE / "releases", prefix=version + "-"))
    extract(bundle, target, version)
    target.chmod(0o755)
    prior = CURRENT.resolve(strict=True)
    activate(target)
    try:
        restart_and_check(version)
    except Exception:
        activate(prior)
        restart_and_check(current)
        status("error", "Lỗi kiểm tra. Đã khôi phục " + current + ".")
    else:
        status("idle", "Đã cập nhật lên " + version + ".")


def main():
    try:
        fd = os.open(REQUEST, os.O_RDONLY | os.O_NOFOLLOW | os.O_NONBLOCK)
    except FileNotFoundError:
        return
    except OSError:
        REQUEST.unlink(missing_ok=True)
        raise
    try:
        with os.fdopen(fd, "rb") as request:
            action = request.read(16)
        if action not in (b"check", b"install") or not KEY.is_file():
            raise ValueError("Invalid request or missing release key")
        run(action.decode("ascii"))
    except Exception as error:
        status("error", "Cập nhật chưa hoàn tất. Kiểm tra lại máy chủ.")
        raise RuntimeError("Update request failed") from error
    finally:
        REQUEST.unlink(missing_ok=True)


if __name__ == "__main__":
    main()
