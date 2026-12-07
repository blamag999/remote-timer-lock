import hashlib
import importlib.util
import io
import json
from pathlib import Path
import tarfile
import tempfile
import unittest
from unittest.mock import patch

import updates

spec = importlib.util.spec_from_file_location("server_update", Path(__file__).with_name("server-update.py"))
worker = importlib.util.module_from_spec(spec)
spec.loader.exec_module(worker)


class UpdateTest(unittest.TestCase):
    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.root = Path(directory.name)
        self.key = self.root / "key.pem"
        self.key.touch()
        self.result = self.root / "status.json"

    def test_on_demand_queue_and_duplicate_request(self):
        self.result.write_text('{"state":"available","available":"2.2.0"}')
        with patch.multiple(updates, KEY=self.key, RESULT=self.result):
            queue = updates.Updates(self.root / "state.json")
            self.assertEqual(queue.submit("install")[0], 202)
            self.assertEqual(queue.request.read_text(), "install")
            self.assertEqual(queue.status()["state"], "working")
            self.assertEqual(queue.submit("check")[0], 409)
            queue.request.unlink()
            self.key.unlink()
            self.assertEqual(queue.submit("check")[0], 503)

    def bundle(self, dangerous_path=None):
        stream = io.BytesIO()
        with tarfile.open(fileobj=stream, mode="w:gz") as archive:
            for name in sorted(worker.FILES | ({dangerous_path} if dangerous_path else set())):
                data = b"2.2.0\n" if name == "VERSION" else b""
                member = tarfile.TarInfo(name)
                member.size = len(data)
                archive.addfile(member, io.BytesIO(data))
        return stream.getvalue()

    def test_bundle_rejects_unexpected_paths(self):
        with self.assertRaises(ValueError):
            worker.extract(self.bundle("../escaped"), self.root, "2.2.0")
        self.assertFalse((self.root.parent / "escaped").exists())

    def test_catalog_ignores_other_components_and_unverified_releases(self):
        default = dict(immutable=True, draft=False, prerelease=False)
        releases = [dict(default, tag_name=tag) for tag in
                    ("windows-v9.0.0", "android-v9.0.0", "server-v2.2.0", "server-v2.10.0")]
        releases.append(dict(default, tag_name="server-v4.0.0", immutable=False))
        releases.append(dict(default, tag_name="server-v5.0.0", prerelease=True))
        with patch.object(worker, "fetch", return_value=json.dumps(releases).encode()):
            self.assertEqual(worker.latest_server_release(), "server-v2.10.0")

    def test_failed_health_check_restores_previous_version(self):
        releases = self.root / "releases"
        previous = releases / "previous"
        previous.mkdir(parents=True)
        (previous / "VERSION").write_text("2.1.0")
        current = self.root / "current"
        current.symlink_to(previous)
        self.result.write_text('{"state":"available","available":"2.2.0"}')
        bundle = self.bundle()
        digest = hashlib.sha256(bundle).hexdigest()

        def health(version):
            self.assertEqual((current / "VERSION").read_text().strip(), version)
            if version == "2.2.0":
                raise RuntimeError("unhealthy")

        with patch.multiple(worker, BASE=self.root, CURRENT=current, RESULT=self.result), \
                patch.object(worker, "manifest", return_value=("server-v2.2.0", "2.2.0", digest)), \
                patch.object(worker, "fetch", return_value=bundle), \
                patch.object(worker, "restart_and_check", side_effect=health) as restart:
            worker.run("install")
        self.assertEqual(restart.call_count, 2)
        self.assertEqual(current.resolve(), previous)
        self.assertEqual(json.loads(self.result.read_text())["state"], "error")
