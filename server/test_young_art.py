import copy
import csv
import hashlib
import json
from pathlib import Path
import tempfile
import unittest

from devices import DeviceRegistry, Learning


DATA = Path(__file__).resolve().parents[1] / "learning"
FIXTURE = ("sun", "book", "swan", "tent", "tomato", "whale", "inside", "hair", "happy", "white")


class YoungArtTest(unittest.TestCase):
    def test_catalog_and_asset_contract(self):
        catalog = json.loads((DATA / "cambridge.json").read_text())
        provenance = {r["word"]: r for r in csv.DictReader(
            (DATA / "staging/starters-flyers/provenance.tsv").read_text().splitlines(), delimiter="\t")}
        rows = {x["word"]: x for x in catalog if "young_art" in x}
        self.assertEqual(rows.keys(), provenance.keys())
        self.assertEqual(len(rows), 577)
        self.assertEqual(sum("sentence" in row["young_art"] for row in rows.values()), 260)
        for word, row in rows.items():
            data = (DATA / row["young_art"]["image"]).read_bytes()
            self.assertLessEqual(len(data), 163840)
            self.assertEqual(data[:8], b"\x89PNG\r\n\x1a\n")
            self.assertEqual(hashlib.sha256(data).hexdigest(), provenance[word]["png_sha256"])

    def test_invalid_metadata_and_legacy_catalog(self):
        catalog = json.loads((DATA / "cambridge.json").read_text())
        row = next(r for r in catalog if r["word"] == "inside")
        for changed in (
            {"image": "art/123.png", "sentence": "Stay ___ the house."},
            {"image": "art/20001.png", "sentence": "Stay inside the ___."},
            {"image": "art/20001.png", "sentence": "Go ___, not ___."},
        ):
            with self.subTest(changed=changed):
                with self.assertRaises(ValueError):
                    Learning.parse(json.dumps([dict(row, young_art=changed)]))
        plain = copy.deepcopy(row)
        del plain["young_art"]
        self.assertEqual(Learning.parse(json.dumps([plain])), {"inside": plain["image"]})

    def test_new_and_older_clients_with_shared_words(self):
        study = Learning(DATA / "cambridge.json")
        test_bank = {w: study.words[w] for w in FIXTURE}
        direct = {study.young_art[w]["image"] for w in FIXTURE[:6]}
        context = {study.young_art[w]["image"] for w in FIXTURE[6:]}
        legacy_context = {study.words[w] for w in FIXTURE[6:]}
        due = {"inside": dict(level=1, due=0)}
        for bank in ("young", "b1"):
            # Force 'inside' to arrive via the shared progress/overdue path, not the current bank.
            study.banks[bank] = {w: path for w, path in test_bank.items() if w != "inside"}
            for interactive, writing, art in ((False, False, False), (True, True, False), (True, True, True)):
                for _ in range(8):
                    lesson = study.lesson(due, 100000, bank, interactive,
                                          writing_prompts=writing, young_art=art)
                    self.assertEqual(set(w for w, _ in lesson["answers"]), set(FIXTURE))
                    found = []
                    pictures = set()
                    for q, (word, answer) in zip(lesson["questions"], lesson["answers"]):
                        paths = {q.get("image", ""), *q.get("options", [])}
                        self.assertFalse(paths & legacy_context)
                        if q.get("prompt_mode") == "context":
                            found.append(q)
                            self.assertEqual(q["kind"], "missing")
                            self.assertEqual(q["image"], study.young_art[word]["image"])
                            self.assertEqual((q["initial"], q["letters"], answer), (word[0], len(word), word))
                            self.assertNotIn("word", q)
                            self.assertNotIn("captions", q)
                            self.assertNotIn("hint", q)
                            self.assertEqual(q["sentence"].count("___"), 1)
                        else:
                            self.assertFalse(paths & context)
                        pictures.update(paths & direct)
                    self.assertEqual(len(found), int(art))
                    self.assertEqual(bool(pictures), art)

    def test_answer_resume_and_downgrade(self):
        with tempfile.TemporaryDirectory() as folder:
            registry = DeviceRegistry(Path(folder) / "state.json", clock=lambda: 100000)
            registry.study.load((DATA / "cambridge.json").read_bytes())
            registry.study.banks["young"] = {w: registry.study.words[w] for w in FIXTURE}
            key = registry.create("Tablet", "test-token")["id"]
            auth, client = "Bearer test-token", "a" * 32
            call = registry.device_request
            call(auth, client, True, {})
            registry.set_learning(key, True)
            registry.get(key).report = {"stage": "locked", "seen": 100000}
            ident = registry.profile_request(dict(action="create", name="An"))["id"]
            registry.profile_request(dict(action="assign", learner_id=ident, device=key))
            old = dict(feedback=True, writing_prompts=True)
            modern = dict(old, young_art_v1=True)
            lesson = call(auth, client, False, modern, "start")[1]
            self.assertNotIn("answers", lesson)
            self.assertNotIn("questions", call(auth, client, False, old, "start")[1])
            self.assertEqual(lesson["id"], call(auth, client, False, modern, "start")[1]["id"])
            index = next(i for i, q in enumerate(lesson["questions"]) if q.get("prompt_mode") == "context")
            saved = registry.profiles[ident]["lesson"]
            value = saved["answers"][index][1]
            for i in range(index):
                previous = saved["answers"][i][1]
                self.assertTrue(call(auth, client, False,
                                     dict(id=lesson["id"], index=i, value=previous), "answer")[1]["correct"])
            reply = call(auth, client, False, dict(id=lesson["id"], index=index, value=f" {value.upper()} "), "answer")[1]
            self.assertTrue(reply["correct"])
