import tempfile
import unittest
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
from unittest.mock import patch

from devices import DeviceRegistry


class Profiles(unittest.TestCase):
    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.path = Path(folder.name) / "state.json"
        self.now = 147599  # 23:59:59 UTC+7
        self.restart()
        self.ident = self.admin("create", name="An")["id"]
        self.keys = []
        for i in range(2):
            key = self.r.create("Tablet " + str(i), "test-" + str(i))["id"]
            self.keys.append(key)
            self.r.device_request("Bearer test-"+str(i), "a"*32, True, {})
            self.poll(i)
            self.admin("assign", device=key)
            self.r.set_learning(key, True)

    def restart(self):
        self.r = DeviceRegistry(self.path, clock=lambda: self.now)
        self.r.study.load((Path(__file__).parents[1]/"learning/cambridge.json").read_bytes())

    def admin(self, action, **kwargs):
        return self.r.profile_request(dict(action=action, learner_id=getattr(self, "ident", ""), **kwargs))

    def call(self, i, action, **body):
        return self.r.device_request("Bearer test-"+str(i), "a"*32, False, body, action)[1]

    def poll(self, i, applied=0):
        return self.call(i, None, nonce="a"*32, session="b"*32, applied=applied, source=applied,
                         stage="locked", remaining=0, offered=0, outcome="none")

    def complete(self, i=0):
        lesson = self.call(i, "start")
        answers = self.r.profiles[self.ident]["lesson"]["answers"]
        self.assertEqual(len(set(w for w, _ in answers)), 10)
        return self.call(i, "submit", id=lesson["id"], answers=[a for w, a in answers])

    def spend(self, i, amount=30):
        return self.call(i, "consume", request_id=str(i)*32, learner_id=self.ident, minutes=amount)

    def test_concurrent(self):
        for _ in range(6):
            self.complete()
        with ThreadPoolExecutor(2) as pool:
            results = list(pool.map(self.spend, (0, 1)))
        self.assertEqual(sum("command_id" in result for result in results), 1)
        self.assertEqual(self.r.funds(self.ident)["balance"], 0)

    def test_partial_ack_restart_midnight(self):
        for _ in range(6):
            self.complete()
        with ThreadPoolExecutor(2) as pool:
            receipts = list(pool.map(lambda i: self.spend(i, 15), (0, 1)))
        self.restart()
        for i, receipt in enumerate(receipts):
            self.assertEqual(self.spend(i, 15), receipt)
            self.assertEqual(self.poll(i)["command"]["minutes"], 15)
            self.assertEqual(self.poll(i)["command"]["id"], receipt["command_id"])
            for _ in range(2):
                self.assertNotIn("command", self.poll(i, 1))
        self.now += 1
        self.assertEqual(self.r.funds(self.ident), dict(used=0, balance=0))
        self.assertEqual(self.spend(0, 15), receipts[0])

    def test_switch_timeout_and_auth(self):
        rid = self.call(0, "start")["id"]
        self.now += 86400
        self.assertEqual(self.call(0, "start")["id"], rid)
        self.call(1, "start")
        self.assertIn("message", self.call(0, "submit", id=rid, answers=[""]*10))
        self.assertFalse(self.r.profiles[self.ident]["progress"])
        self.assertEqual(self.r.device_request("Bearer wrong", "a"*32, False, {}, "consume")[0], 401)
        self.assertEqual(self.complete(1)["balance"], 5)
        self.assertIn("message", self.spend(0, 5))

    def test_export_merge_rollback(self):
        self.complete()
        data = self.admin("export", format="JSON", scope="all")
        self.assertEqual(len(data["events"]), 10)
        for key in ("balance", "token", "devices", "earned", "results"):
            self.assertNotIn(key, str(data.keys()))
        for fmt in ("CSV", "TSV"):
            self.assertIn("," if fmt == "CSV" else "\t", self.admin("export", format=fmt, scope="all")["text"])
        before = self.r.profiles[self.ident]["progress"]
        self.ident = self.admin("create", name="Bình")["id"]
        self.assertEqual(self.admin("preview", data=data)["words"], 10)
        with self.assertRaises(ValueError):
            self.admin("preview", data=dict(data, schema_version=99))
        with patch("devices.write_atomic", side_effect=[None, OSError()]):
            with self.assertRaises(OSError):
                self.admin("import", data=data, confirm=True)
        self.restart()
        self.assertFalse(self.r.profiles[self.ident]["progress"])
        for n in (10, 0):
            self.assertEqual(self.admin("import", data=data, confirm=True)["events"], n)
        self.assertEqual(self.r.profiles[self.ident]["progress"], before)
        self.assertEqual(self.r.funds(self.ident)["balance"], 0)

    def test_migration_and_assignment(self):
        c = self.r.get(self.keys[0])
        c.learning.update(progress={"apple": dict(level=2, seen=1, due=8)},
                          b1_progress={"apple": dict(level=3, seen=1, due=15)})
        for _ in range(2):
            self.admin("migrate", device=self.keys[0], confirm=True)
        self.assertEqual(self.r.profiles[self.ident]["progress"]["apple"]["level"], 2)
        self.assertEqual(c.learning["b1_progress"]["apple"]["level"], 3)
        c.issue(30)
        # V5 allows assignment with a pending command; timer/command must remain unchanged.
        pending = c.pending.copy()
        self.admin("assign", device=self.keys[0])
        self.assertEqual(c.pending, pending)
        with self.assertRaises(ValueError):
            self.admin("migrate", device=self.keys[0], confirm=True)

    def test_meaning_choices_resume_and_reward(self):
        lesson = self.call(0, "start", feedback=True)
        rid = lesson["id"]
        questions = lesson["questions"]
        self.assertEqual(questions, self.call(0, "start", feedback=True)["questions"])
        answers = [v for w, v in self.r.profiles[self.ident]["lesson"]["answers"]]
        index = next(i for i, q in enumerate(questions) if q["kind"] == "meaning")
        answers[index] = next(v for v in questions[index]["options"] if v != answers[index])
        for i, value in enumerate(answers):
            feedback = self.call(0, "answer", id=rid, index=i, value=value)
            self.assertEqual(feedback["correct"], i != index)
        result = self.call(0, "submit", id=rid, answers=answers)
        self.assertEqual(result["score"], 9)
        self.assertEqual(result, self.call(0, "submit", id=rid, answers=answers))
        self.assertEqual(self.r.funds(self.ident)["balance"], 5)

    def test_partial_feedback_is_immutable_and_unscored(self):
        lesson = self.call(0, "start", feedback=True)
        profile = self.r.profiles[self.ident]
        answers = [v for w, v in profile["lesson"]["answers"]]
        rid = lesson["id"]
        for index, answer in enumerate(answers):
            feedback = self.call(0, "answer", id=rid, index=index, value=answer)
            self.assertTrue(feedback["correct"])
            self.assertEqual(feedback, self.call(0, "answer", id=rid, index=index, value=""))
            self.assertFalse(self.r.profiles[self.ident]["progress"])
            if index == 4:
                self.restart()
                self.assertEqual(self.call(0, "start", feedback=True)["draft"], answers[:5])
        result = self.call(0, "submit", id=rid, answers=answers)
        self.assertEqual(result["score"], 10)
        self.assertEqual(len(result["review_items"]), 10)
        self.assertTrue(all(row["correct"] and not row["unknown"] for row in result["review_items"]))
        self.assertEqual(result, self.call(0, "submit", id=rid, answers=answers))
        self.assertEqual(len(self.r.profiles[self.ident]["progress"]), 10)
        self.poll(0)
        self.spend(0, 5)
        self.assertTrue(self.poll(0)["command"]["reward"])

    def test_rank_requires_both_skills(self):
        rows = {}
        def answer(day, kind, correct=True):
            self.r.apply_event(rows, dict(word_id="pen", at=day*86400, kind=kind, correct=correct))
            return rows["pen"]["level"]
        self.assertEqual(answer(0, "recall"), 0)
        for i in range(1, 6):
            self.assertEqual(answer(i*60, "image_word"), min(i, 4))
        self.assertEqual(answer(300, "letters"), 4)
        self.assertEqual(answer(360, "letters"), 5)
        self.assertEqual(answer(361, "letters", False), 4)

    def test_new_membership_and_shared_due(self):
        import json
        rows = json.loads((Path(__file__).parents[1]/"learning/cambridge.json").read_text())
        group = [r for r in rows if r.get("meaning") and r["word"] != "apple"][:20]
        for row in group:
            row["banks"] = ["c2", "topic"]
        self.r.study.load(json.dumps(rows))
        self.assertEqual(self.r.study.bank("topic"), self.r.study.bank("c2"))
        self.r.set_learning(self.keys[0], True, "topic")
        lesson = self.r.study.lesson({"apple": dict(level=3, due=0)}, self.now, "topic", True)
        self.assertIn("apple", [w for w, _ in lesson["answers"]])
        self.assertEqual(len(lesson["answers"]), 10)

    def test_migrated_progress_without_events_round_trip(self):
        self.r.get(self.keys[0]).learning.update(progress={"apple": dict(level=2, seen=1, due=8)})
        self.admin("migrate", device=self.keys[0], confirm=True)
        data = self.admin("export", format="JSON", scope="all")
        self.ident = self.admin("create", name="Bình")["id"]
        self.admin("import", data=data, confirm=True)
        self.assertEqual(self.r.profiles[self.ident]["progress"]["apple"]["level"], 2)
        self.assertFalse(self.r.profiles[self.ident]["events"])

    def test_failed_debit_blocks_delivery(self):
        self.complete()
        with patch("controller.write_atomic", side_effect=OSError()):
            with self.assertRaises(OSError):
                self.spend(0, 5)
        with self.assertRaises(OSError):
            self.poll(0)
        self.restart()
        self.assertNotIn("command", self.poll(0))
        self.assertEqual(self.r.funds(self.ident)["balance"], 5)

    def test_unassigned_and_conflicting_receipt(self):
        self.complete()
        self.spend(0, 5)
        with self.assertRaises(ValueError):
            self.call(1, "consume", learner_id=self.ident, minutes=5, request_id="0"*32)
        self.r.profile_request(dict(action="assign", device=self.keys[1], learner_id=""))
        self.assertIn("message", self.call(1, "start"))
        self.assertIn("message", self.spend(1, 5))

    def test_cancel_draft_not_restored_and_no_reward(self):
        start = self.call(0, "start", feedback=True)
        self.call(0, "answer", id=start["id"], index=0, value="")
        self.call(0, "cancel", id=start["id"])
        self.restart()
        again = self.call(0, "start", feedback=True)
        self.assertNotEqual(again["id"], start["id"])
        self.assertEqual(again["draft"], [])
        self.assertIn("message", self.call(0, "submit", id=start["id"], answers=[""]*10))
        self.assertEqual(self.r.funds(self.ident)["used"], 0)

    def test_daily_limit_separates_review_with_a_completed_round(self):
        def start(device=0):
            lesson = self.call(device, "start")
            draft = self.r.profiles[self.ident]["lesson"]
            return lesson["id"], dict(draft["answers"])

        first_id, first = start()
        questions = self.r.profiles[self.ident]["lesson"]["questions"]
        independent = [w for w, question in zip(first, questions) if question["kind"] != "recall"]
        word = independent[0]
        answers = ["" if w == word else expected for w, expected in first.items()]
        result = self.call(0, "submit", id=first_id, answers=answers)
        self.assertEqual((result["score"], result["reward"]), (9, 5))
        self.assertEqual(self.call(0, "submit", id=first_id, answers=answers), result)
        self.assertEqual(self.admin("stats")["all"]["today"],
                         dict(rounds=1, assessed=10, reviewed=0,
                              first_total=len(independent), first_correct=len(independent)-1))

        # A different device shares the learner's current day and sees no word from round one.
        second_id, second = start(1)
        self.assertFalse(first.keys() & second.keys())
        self.call(1, "submit", id=second_id, answers=list(second.values()))
        self.restart()

        third_id, third = start()
        self.assertEqual(first.keys() & third.keys(), {word})
        self.call(0, "submit", id=third_id,
                  answers=["" if w == word else expected for w, expected in third.items()])
        self.complete(1)
        _, fifth = start()
        self.assertNotIn(word, fifth)

        today = self.admin("stats")["all"]["today"]
        self.assertEqual(today["rounds"], 4)
        self.assertEqual(today["assessed"], 39)
        self.assertEqual(today["reviewed"], 1)
        self.assertLessEqual(today["first_correct"], today["first_total"])
        self.assertEqual(self.r.funds(self.ident)["balance"], 20)

    def test_abandoned_answer_counts_once_and_does_not_advance_the_gap(self):
        lesson = self.call(0, "start", feedback=True)
        answer = self.call(0, "answer", id=lesson["id"], index=0, value="")
        self.assertFalse(answer["correct"])
        self.assertEqual(self.call(0, "answer", id=lesson["id"], index=0, value="other"), answer)
        self.restart()
        self.assertEqual(self.call(0, "start", feedback=True)["draft"], [""])

        other = self.call(1, "start", feedback=True)
        self.assertNotIn(answer["word"], dict(self.r.profiles[self.ident]["lesson"]["answers"]))
        self.call(1, "cancel", id=other["id"])
        skipped = self.call(0, "start")
        self.assertNotIn(answer["word"], dict(self.r.profiles[self.ident]["lesson"]["answers"]))
        draft = self.r.profiles[self.ident]["lesson"]
        self.assertEqual(self.admin("stats")["all"]["today"]["assessed"], 0)
        self.call(0, "submit", id=skipped["id"], answers=[expected for _, expected in draft["answers"]])
        self.call(1, "start", feedback=True)
        self.assertIn(answer["word"], dict(self.r.profiles[self.ident]["lesson"]["answers"]))
        self.assertEqual(self.r.profiles[self.ident]["daily_study"]["words"][answer["word"]]["count"], 1)

    def test_old_profile_builds_daily_state_from_completed_events(self):
        self.complete()
        before = self.admin("stats")["all"]["today"]
        profile = self.r.profiles[self.ident].copy()
        assessed = set(profile["progress"])
        del profile["daily_study"]
        self.r.commit_profile(self.ident, profile)
        self.restart()
        self.assertEqual(self.admin("stats")["all"]["today"], before)
        self.call(0, "start")
        self.assertFalse(assessed & dict(self.r.profiles[self.ident]["lesson"]["answers"]).keys())

    def test_daily_limit_reports_exhaustion_and_resets_at_vietnam_midnight(self):
        words = list(self.r.study.bank("young"))[:10]
        self.r.study.banks["young"] = {word: self.r.study.words[word] for word in words}
        self.complete()
        start = self.call(0, "start")
        self.assertEqual(start["message"], "Đã hết từ phù hợp hôm nay.")
        self.assertEqual(self.admin("stats")["all"]["today"]["assessed"], 10)
        self.now += 1
        self.assertEqual(self.admin("stats")["all"]["today"]["assessed"], 0)
        self.assertEqual(len(self.call(0, "start")["questions"]), 10)

    def test_midnight_draft_counts_answer_on_its_actual_day(self):
        lesson = self.call(0, "start", feedback=True)
        answer = self.call(0, "answer", id=lesson["id"], index=0, value="")
        self.now += 1
        self.restart()
        second = self.call(0, "answer", id=lesson["id"], index=1, value="")
        self.call(0, "cancel", id=lesson["id"])
        words = self.r.profiles[self.ident]["daily_study"]["words"]
        self.assertNotIn(answer["word"], words)
        self.assertEqual(words[second["word"]]["count"], 1)

    def test_day_change_keeps_issued_command_and_expires_unused_funds(self):
        self.complete()
        self.complete()
        receipt = self.spend(0, 5)
        self.now += 1
        self.assertEqual(self.r.funds(self.ident), {"balance": 0, "used": 0})
        self.assertEqual(self.poll(0)["command"]["id"], receipt["command_id"])
        self.assertIn("message", self.spend(1, 5))

    def test_unicode_tsv_and_formula_escape(self):
        self.complete()
        word = next(iter(self.r.profiles[self.ident]["progress"]))
        self.r.study.details[word] = "=1+1"
        for fmt in ("CSV", "TSV"):
            text = self.admin("export", format=fmt, scope="all")["text"]
            self.assertIn("'=1+1", text)
            self.assertTrue(any(ord(ch) > 127 for ch in text))
            if fmt == "TSV":
                self.assertTrue(all(len(row.split("\t")) == 2 for row in text.splitlines()))
