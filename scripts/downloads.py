"""Refresh only the download table after a component has been published."""
import base64
import json
import os
from pathlib import Path
import re
import subprocess
import time

PACKAGES = {
    "android": ("📱 Android", "APK", "timer-lock-android-v{}.apk"),
    "windows": ("🖥️ Windows", "ZIP x64", "timer-lock-windows-v{}-win-x64.zip"),
    "server": ("🖧 Server TX3", "TAR.GZ cài mới", "timer-lock-dashboard-bootstrap-v{}.tar.gz"),
}
START = "<!-- downloads:start -->"
END = "<!-- downloads:end -->"


def table(releases, repo):
    latest = {}
    for item in releases:
        tag = item["tag_name"]
        match = re.fullmatch(r"(android|windows|server)-v([0-9]+\.[0-9]+\.[0-9]+)", tag)
        if not match or item["draft"] or item["prerelease"]:
            continue
        component, version = match.groups()
        number = tuple(map(int, version.split(".")))
        filename = PACKAGES[component][2].format(version)
        if not any(a["name"] == filename and a["state"] == "uploaded" and a["size"] > 0 for a in item["assets"]):
            continue
        if component not in latest or number > latest[component][0]:
            latest[component] = number, version, tag, filename

    base = f"https://github.com/{repo}/releases"
    rows = ["| Thành phần | Bản ổn định | Tải xuống |", "| --- | --- | --- |"]
    for component, (name, label, _) in PACKAGES.items():
        number, version, tag, filename = latest[component]
        if component == "windows" and number >= (2, 3, 0):
            name += " Lite"
        rows.append(f"| [{name}]({base}?q={component}-v) | [v{version}]({base}/tag/{tag}) | [{label}]({base}/download/{tag}/{filename}) |")
    return "\n".join(rows)


def update(readme, releases, repo):
    if readme.count(START) != 1 or readme.count(END) != 1:
        raise ValueError("Missing or duplicate README markers")
    before, rest = readme.split(START)
    _, after = rest.split(END)
    return before + START + "\n\n" + table(releases, repo) + "\n\n" + END + after


def refresh():
    repo = os.environ["GITHUB_REPOSITORY"]
    expected = os.environ["PUBLISHED_TAG"]
    def api(path, data=None):
        args = ["gh", "api", f"repos/{repo}/{path}"]
        if data:
            args += ["-X", "PUT", "--input", "-"]
        return json.loads(subprocess.check_output(args, text=True, input=json.dumps(data) if data else None))

    for attempt in range(4):
        # Read main again on conflict so concurrent releases preserve each other's rows.
        file = api("contents/README.md?ref=main")
        current = base64.b64decode(file["content"]).decode()
        releases = []
        while True:
            page = api(f"releases?per_page=100&page={len(releases) // 100 + 1}")
            releases.extend(page)
            if len(page) < 100:
                break
        if any(r["tag_name"] == expected and not r["draft"] for r in releases):
            updated = update(current, releases, repo)
            if updated == current:
                return
            try:
                api("contents/README.md", dict(branch="main", sha=file["sha"],
                    message=f"Refresh downloads after {expected}",
                    content=base64.b64encode(updated.encode()).decode()))
                return
            except subprocess.CalledProcessError:
                if attempt == 3:
                    raise
        time.sleep(2 ** attempt)
    raise RuntimeError("Published tag missing from release catalog")


if __name__ == "__main__":
    refresh()
