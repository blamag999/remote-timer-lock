import json
from pathlib import Path
import tempfile
import unittest

from devices import DeviceRegistry, KINDS, Learning, advance


class LearningTest(unittest.TestCase):
    def test_interactive_meaning_options(self):
        study = Learning(Path(__file__).parents[1] / "learning/cambridge.json")
        study.banks["small"] = dict.fromkeys(list(study.bank("young"))[:10], "")
        for i, word in enumerate(study.banks["small"]):
            study.details[word] = f"Nghĩa {i}"
        for bank in ("young", "b1", "small"):
            for _ in range(10):
                lesson = study.lesson({}, 100000, bank, interactive=True)
                self.assertEqual(len(set(w for w, _ in lesson["answers"])), 10)
                used = set()
                for q, (word, answer) in zip(lesson["questions"], lesson["answers"]):
                    self.assertNotEqual(q["kind"], "pairs")
                    if q["kind"] != "meaning":
                        continue
                    self.assertEqual(q["word"], word)
                    self.assertEqual(answer, study.details[word].strip())
                    self.assertEqual(q["options"].count(answer), 1)
                    self.assertEqual(len(q["options"]), 3)
                    for option in q["options"]:
                        key = option.strip().casefold()
                        self.assertTrue(key)
                        self.assertNotIn(key, used)
                        used.add(key)
                self.assertGreaterEqual(len(used), 9)

    def test_new_rounds_have_seven_supported_forms_and_hide_full_answers(self):
        study = Learning(Path(__file__).parents[1] / "learning/cambridge.json")
        seen = set()
        for bank in ("young", "b1"):
            for _ in range(15):
                lesson = study.lesson({}, 100000, bank, interactive=True, writing_prompts=True)
                self.assertEqual(len(lesson["questions"]), 10)
                self.assertEqual(len({w for w, _ in lesson["answers"]}), 10)
                for q, (word, expected) in zip(lesson["questions"], lesson["answers"]):
                    mode = q.get("prompt_mode")
                    self.assertNotIn(q["kind"], ("recall", "pairs"))
                    seen.add(mode or q["kind"])
                    if mode:
                        self.assertEqual(q["kind"], "missing")
                        self.assertEqual(word, expected)
                        self.assertNotIn("word", q)
                        if mode == "picture":
                            self.assertTrue(q["image"].startswith("art/"))
                        else:
                            self.assertEqual(mode, "vi")
                            self.assertNotIn("image", q)
                            self.assertEqual(q["hint"], study.details[word].strip())
                    elif q["kind"] == "missing":
                        self.assertEqual(q["word"].count("_"), 1)
                        self.assertEqual(word[q["word"].index("_")], expected)
        self.assertEqual(seen, {"word_image", "image_word", "meaning", "missing", "letters", "picture", "vi"})
        study.banks["same"] = dict.fromkeys(list(study.bank("young"))[:10], "")
        study.details.update({word: "Một nghĩa trùng nhau" for word in study.banks["same"]})
        lesson = study.lesson({}, 100000, "same", interactive=True, writing_prompts=True)
        self.assertTrue(all(q.get("prompt_mode") != "vi" for q in lesson["questions"]))

    def test_writing_capability_preserves_saved_rounds_and_grades_full_word(self):
        with tempfile.TemporaryDirectory() as folder:
            registry = DeviceRegistry(Path(folder) / "state.json", clock=lambda: 100000)
            registry.study.load((Path(__file__).parents[1] / "learning/cambridge.json").read_bytes())
            key = registry.create("Tablet", "test-token")["id"]
            auth, client = "Bearer test-token", "a" * 32
            call = registry.device_request
            call(auth, client, True, {})
            registry.set_learning(key, True)
            registry.get(key).report = {"stage": "locked", "seen": 100000}
            ident = registry.profile_request(dict(action="create", name="An"))["id"]
            registry.profile_request(dict(action="assign", learner_id=ident, device=key))

            old = call(auth, client, False, {"feedback": True}, "start")[1]
            self.assertTrue(all(q["kind"] != "recall" and "prompt_mode" not in q for q in old["questions"]))
            draft = registry.profiles[ident]["lesson"]
            word = draft["answers"][0][0]
            draft["questions"][0] = dict(kind="recall", word=word)
            draft["answers"][0][1] = word
            old_answer = dict(id=old["id"], index=0, value=word)
            self.assertTrue(call(auth, client, False, old_answer, "answer")[1]["correct"])

            start = dict(feedback=True, writing_prompts=True)
            resumed = call(auth, client, False, start, "start")[1]
            self.assertEqual(resumed["id"], old["id"])
            self.assertEqual(resumed["questions"][0]["kind"], "recall")
            self.assertEqual(resumed["draft"], [word])

            fresh = call(auth, client, False, dict(start, new=True), "start")[1]
            self.assertNotEqual(fresh["id"], old["id"])
            self.assertIn("vi", {q.get("prompt_mode") for q in fresh["questions"]})
            limited = call(auth, client, False, {"feedback": True}, "start")[1]
            self.assertNotIn("questions", limited)
            self.assertEqual(registry.profiles[ident]["lesson"]["id"], fresh["id"])
            expected = registry.profiles[ident]["lesson"]["answers"]
            answers = [" "+value.upper()+" " for _, value in expected]
            for i, answer in enumerate(answers):
                result = call(auth, client, False, dict(id=fresh["id"], index=i, value=answer), "answer")[1]
                self.assertTrue(result["correct"])
            result = call(auth, client, False, dict(id=fresh["id"], answers=answers), "submit")[1]
            self.assertEqual((result["score"], result["reward"]), (10, 5))
            for q, (target, _) in zip(fresh["questions"], expected):
                if q.get("prompt_mode"):
                    self.assertEqual(registry.profiles[ident]["progress"][target]["spelling"], 1)

    def test_cambridge(self):
        study = Learning(Path(__file__).parents[1] / "learning/cambridge.json")
        for bank, count in (("young", 1190), ("b1", 2809)):
            words = study.bank(bank)
            self.assertEqual(len(words), count)
            self.assertTrue({"zoo", "apple", "dinosaur"} <= words.keys())
            for _ in range(10):
                lesson = study.lesson({}, 100000, bank)
                self.assertEqual(len(set(w for w, _ in lesson["answers"])), 10)
                for q, (word, _) in zip(lesson["questions"], lesson["answers"]):
                    self.assertIn(word, words)
                    if not words[word]:
                        if word in study.details:
                            self.assertIn(q["kind"], ("letters", "missing"))
                            self.assertEqual(q["hint"], study.details[word])
                        else:
                            self.assertEqual(q["kind"], "letters")
                    self.assertNotIn("", q.get("options", []))
                    for path in q.get("options", []) + [q.get("image", "")]:
                        if path.startswith("art/"):
                            self.assertTrue(q["captions"][path])
        young = study.bank("young")
        self.assertTrue(all(study.details[w].strip() for w in young))
        for image in filter(bool, young.values()):
            self.assertLessEqual((study.cache.parent / image).stat().st_size, 65536)
        self.assertEqual(study.details["zoo"], "sở thú")
        self.assertEqual(study.details["children"], "những đứa trẻ")
        self.assertEqual({q["kind"] for q in study.lesson({}, 100000)["questions"]}, set(KINDS) - {"recall"})
        due = [w for w in young if not young[w]][:10]
        progress = {w: {"due": 0, "level": 1} for w in due}
        lesson = study.lesson(progress, 100000)
        self.assertGreaterEqual(len({w for w, _ in lesson["answers"]} & set(due)), 3)
        self.assertEqual(len(lesson["questions"]), 10)
        self.assertNotIn("ability", study.bank("young"))
        self.assertIn("ability", study.bank("b1"))

    def test_shared_catalog(self):
        raw = (Path(__file__).parents[1] / "learning/catalog.json").read_bytes()
        with tempfile.TemporaryDirectory() as folder:
            learning = Learning(Path(folder) / "vocabulary.json")
            learning.load(raw)
            rows = json.loads(raw)
            self.assertEqual({row["level"] for row in rows}, {"starters", "movers", "flyers"})
            self.assertEqual({row["part_of_speech"] for row in rows}, {"noun", "verb", "adjective"})
            self.assertEqual(learning.details.keys(), learning.words.keys())
            for row in rows:
                image = Path(__file__).parents[1] / "learning" / row["image"]
                self.assertLess(image.stat().st_size, 65536)
                self.assertTrue(image.read_bytes().startswith(b"\x89PNG\r\n\x1a\n"))
            self.assertEqual(len(set(learning.words.values())), len(learning.words))
            # Old cached catalogs may still contain a unit field.
            self.assertEqual(learning.parse('[{"word":"pen","unit":"3-8","image":"🖊️"}]'), {"pen": "🖊️"})
            with self.assertRaises(ValueError):
                learning.parse('[{"word":"pen","image":"🖊️"},{"word":"pencil","image":"🖊️"}]')
            seen = set()
            for _ in range(20):
                lesson = learning.lesson({}, 100000)
                self.assertEqual(len(set(word for word, _ in lesson["answers"])), 10)
                self.assertEqual({q["kind"] for q in lesson["questions"]}, set(KINDS) - {"recall"})
                self.assertTrue(all(len(set(q["options"])) == len(q["options"])
                                    for q in lesson["questions"] if "options" in q))
                self.assertLess(len(json.dumps(lesson["questions"])), 16384)
                seen.update(word for word, _ in lesson["answers"])
            for level in ("starters", "movers", "flyers"):
                self.assertTrue(any(row["word"] in seen for row in rows if row["level"] == level))

    def test_bank_selection_and_progress(self):
        with tempfile.TemporaryDirectory() as folder:
            registry = DeviceRegistry(Path(folder) / "state.json")
            device = registry.create("Tablet", "test-token")["id"]
            registry.study.load(json.dumps([
                dict(word="apple", image="🍎", level="starters"),
                dict(word="factory", image="🏭", level="b1"),
            ]))
            selected = registry.set_learning(device, True, "b1")
            self.assertEqual(selected["study_bank"], "b1")
            self.assertEqual(set(registry.study.bank("b1")), {"factory"})
            self.assertEqual(set(registry.study.bank("young")), {"apple"})
            state = registry.get(device).learning
            state["b1_progress"] = {"factory": {"level": 4}}
            report = registry.list()[0]["study_progress"]
            self.assertEqual(report["b1"], dict(total=1, seen=1, mastered=1))
            self.assertEqual(report["young"], dict(total=1, seen=0, mastered=0))
            state["lesson"] = {"id": "old"}
            registry.set_learning(device, True, "young")
            self.assertNotIn("lesson", state)
            self.assertIn("factory", state["b1_progress"])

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
            # A seven-round reward test needs enough unique words under the daily scheduling rules.
            registry.study.load((Path(__file__).parents[1] / "learning/cambridge.json").read_bytes())
            key = registry.create("Tablet", "test-token")["id"]
            client = "a" * 32
            auth = "Bearer test-token"
            call = registry.device_request
            call(auth, client, True, {})
            self.assertIn("message", call(auth, client, False, {}, "start")[1])
            registry.set_learning(key, True)
            controller = registry.get(key)
            controller.report = {"stage": "locked", "seen": now}
            ident = registry.profile_request(dict(action="create", name="An"))["id"]
            registry.profile_request(dict(action="assign", learner_id=ident, device=key))
            for run in range(7):
                with controller.lock:
                    controller.pending = None
                    controller.report = {"stage": "locked", "seen": now}
                lesson = call(auth, client, False, {}, "start")[1]
                self.assertEqual(len(lesson["questions"]), 10)
                self.assertNotIn("answers", lesson)
                answers = [pair[1] for pair in registry.profiles[ident]["lesson"]["answers"]]
                if run == 0:
                    answers[:2] = ["", ""]
                body = dict(id=lesson["id"], answers=answers)
                result = call(auth, client, False, body, "submit")[1]
                self.assertEqual(result["reward"], 5 if run < 6 else 0)
                self.assertEqual(len(result["review"]), 10)
                self.assertEqual(call(auth, client, False, body, "submit")[1], result)
                self.assertEqual(controller.sequence, 0)
            self.assertEqual(registry.funds(ident)["balance"], 30)
            saved = DeviceRegistry(path, clock=lambda: now)
            self.assertEqual(saved.funds(ident)["balance"], 30)
            now += 86400
            controller.report = {"stage": "locked", "seen": now}
            lesson = call(auth, client, False, {}, "start")[1]
            controller.issue(0)
            body = dict(id=lesson["id"], answers=[p[1] for p in registry.profiles[ident]["lesson"]["answers"]])
            self.assertEqual(registry.funds(ident)["balance"], 0)
            self.assertEqual(call(auth, client, False, body, "submit")[1]["reward"], 5)
            debit = dict(request_id="f"*32, minutes=5, learner_id=ident)
            self.assertIn("message", call(auth, client, False, debit, "consume")[1])
            self.assertEqual(controller.pending["minutes"], 0)
