import json
from pathlib import Path
import tempfile
import unittest

from devices import DeviceRegistry, KINDS, advance


class LearningTest(unittest.TestCase):
    def test_spaced_review(self):
        progress = {}
        answers = [["pen", "pen"]]
        self.assertEqual(advance(progress, answers, [" PEN "], 1), 1)
        self.assertEqual(progress["pen"]["due"], 2)
        advance(progress, answers, ["pen"], 1)
        self.assertEqual(progress["pen"]["due"], 2)
        advance(progress, answers, ["pen"], 2)
        self.assertEqual(progress["pen"]["due"], 5)
        advance(progress, answers, [""], 3)
        self.assertEqual(progress["pen"]["due"], 3)

    def test_reward_replay_cap_and_parent_command(self):
        with tempfile.TemporaryDirectory() as folder:
            path = Path(folder) / "state.json"
            now = 100000
            registry = DeviceRegistry(path, clock=lambda: now)
            registry.study.words = registry.study.parse(
                (Path(__file__).parents[1] / "learning/catalog.json").read_bytes())
            key = registry.create("Tablet", "test-token")["id"]
            client = "a" * 32
            auth = "Bearer test-token"
            call = registry.device_request
            call(auth, client, True, {})
            self.assertIn("message", call(auth, client, False, {}, "start")[1])
            registry.set_learning(key, ["3-8"])
            controller = registry.get(key)
            for run in range(7):
                with controller.lock:
                    controller.pending = None
                    controller.report = {"stage": "locked", "seen": now}
                lesson = call(auth, client, False, {}, "start")[1]
                self.assertEqual(len(lesson["questions"]), 10)
                self.assertEqual(set(q["kind"] for q in lesson["questions"]), set(KINDS))
                self.assertNotIn("answers", lesson)
                answers = [pair[1] for pair in controller.learning["lesson"]["answers"]]
                if run == 0:
                    answers[:2] = ["", ""]
                body = dict(id=lesson["id"], answers=answers)
                result = call(auth, client, False, body, "submit")[1]
                self.assertEqual(result["reward"], 5 if run < 6 else 0)
                self.assertEqual(call(auth, client, False, body, "submit")[1], result)
                self.assertEqual(controller.sequence, min(run + 1, 6))
            self.assertEqual(registry.get(key).learning["minutes"], 30)
            saved = DeviceRegistry(path, clock=lambda: now)
            self.assertEqual(saved.get(key).learning["minutes"], 30)
            now += 86400
            controller.report = {"stage": "locked", "seen": now}
            lesson = call(auth, client, False, {}, "start")[1]
            controller.issue(0)
            body = dict(id=lesson["id"], answers=[p[1] for p in controller.learning["lesson"]["answers"]])
            self.assertEqual(call(auth, client, False, body, "submit")[1]["reward"], 0)
            self.assertEqual(controller.pending["minutes"], 0)
