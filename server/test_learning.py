import hashlib
import importlib.util
import json
from pathlib import Path
import random
import re
import struct
import sys
import tempfile
import unittest

from devices import CONFUSION_GROUPS, DeviceRegistry, KINDS, Learning, advance


class LearningTest(unittest.TestCase):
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
                            self.assertIn(q["kind"], ("letters", "missing", "recall"))
                            self.assertEqual(q["hint"], study.details[word])
                        else:
                            self.assertEqual(q["kind"], "recall")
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
        self.assertEqual({q["kind"] for q in study.lesson({}, 100000)["questions"]}, set(KINDS))
        due = [w for w in young if not young[w]][:10]
        progress = {w: {"due": 0} for w in due}
        lesson = study.lesson(progress, 100000)
        self.assertEqual({w for w, _ in lesson["answers"]}, set(due))
        self.assertEqual({q["kind"] for q in lesson["questions"]}, {"letters", "missing", "recall"})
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
                self.assertEqual({q["kind"] for q in lesson["questions"]}, set(KINDS))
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
            registry.study.load(
                (Path(__file__).parents[1] / "learning/catalog.json").read_bytes())
            key = registry.create("Tablet", "test-token")["id"]
            client = "a" * 32
            auth = "Bearer test-token"
            call = registry.device_request
            call(auth, client, True, {})
            self.assertIn("message", call(auth, client, False, {}, "start")[1])
            registry.set_learning(key, True)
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
                self.assertEqual(len(result["review"]), 10)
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

    def test_illustrated_assets_integrity(self):
        root = Path(__file__).parents[1] / "learning"
        raw = (root / "cambridge.json").read_bytes()
        self.assertLessEqual(len(raw), 524_288)
        rows = json.loads(raw)
        by_word = {row["word"]: row for row in rows}

        baseline = {item["word"]: item["image"] for item in json.loads((root / "catalog.json").read_bytes())}
        baseline.update(json.loads((root / "fluent.json").read_bytes()))
        review = json.loads((root / "content-review.json").read_bytes())["art"]
        compat = json.loads((root / "young-art-main-v1.json").read_bytes())
        self.assertTrue((root / "art/025.png").exists())
        for word, img in baseline.items():
            if word in by_word:
                reviewed = review.get(word, {"image": img})["image"]
                if word in compat:
                    self.assertEqual(compat[word]["previous"], reviewed)
                self.assertEqual(by_word[word].get("image"), compat.get(word, {"image": reviewed})["image"])
            self.assertTrue((root / img).exists())
        for word, decision in review.items():
            old_image = decision["previous"]
            self.assertTrue((root / old_image).exists())
            reviewed = decision["image"]
            if word in compat:
                self.assertEqual(compat[word]["previous"], reviewed)
            self.assertEqual(by_word[word].get("image"), compat.get(word, {"image": reviewed})["image"])
            if decision["image"]:
                self.assertNotEqual(old_image, decision["image"])
                path = root / decision["image"]
                self.assertEqual(hashlib.sha256(path.read_bytes()).hexdigest(), decision["sha256"])
                self.assertEqual(decision["source"], "project-original-imagegen")
                self.assertTrue(decision["review_note"])
            else:
                self.assertTrue(by_word[word]["meaning"])

        v1 = json.loads((root / "young-art-v1.json").read_bytes())
        self.assertEqual(v1, {row["word"]: row["young_art"] for row in rows if "young_art" in row})
        self.assertEqual(len(v1), 577)
        self.assertEqual({w for w, x in v1.items() if "sentence" not in x}, set(compat))
        self.assertEqual(len(compat), 317)
        pairs = {}
        for w, x in v1.items():
            self.assertTrue((root / x["image"]).is_file())
            if w in compat:
                legacy = compat[w]["image"]
                self.assertEqual(by_word[w]["image"], legacy)
                self.assertEqual(hashlib.sha256((root / legacy).read_bytes()).hexdigest(), compat[w]["sha256"])
                pairs[Path(legacy).name] = Path(x["image"]).name
            else:
                self.assertNotEqual(by_word[w].get("image"), x["image"])
                self.assertEqual(x["sentence"].count("___"), 1)
        seen_paths = set()
        for row in rows:
            img = row.get("image")
            if not img:
                continue
            self.assertRegex(img, r"^art/[0-9]{3,5}\.png$")
            self.assertNotIn(img, seen_paths)
            seen_paths.add(img)
            self.assertTrue((root / img).exists(), f"Missing {root / img}")

        seen_hashes = {}
        art_files = sorted((root / "art").glob("*.png"))
        self.assertGreaterEqual(len(art_files), 689)
        for path in art_files:
            data = path.read_bytes()
            self.assertTrue(data.startswith(b"\x89PNG\r\n\x1a\n"))
            self.assertTrue(data[12:16] == b"IHDR")
            width, height = struct.unpack(">II", data[16:24])
            self.assertGreaterEqual(width, 1)
            self.assertGreaterEqual(height, 1)
            self.assertLessEqual(width, 640)
            self.assertLessEqual(height, 640)
            self.assertGreaterEqual(len(data), 1)
            code = int(path.stem)
            if 20000 <= code < 21000:
                self.assertLessEqual(len(data), 163_840)
            else:
                self.assertLessEqual(len(data), 65_536)
                if code <= 30 or code >= 201:
                    self.assertLessEqual(len(data), 64_000)
            digest = hashlib.sha256(data).hexdigest()
            if digest in seen_hashes:
                self.assertEqual(pairs.get(path.name), seen_hashes[digest],
                                 f"Unexpected duplicate PNG for {path.name}")
            else:
                seen_hashes[digest] = path.name

    def test_illustrations_metadata_and_reimport(self):
        root = Path(__file__).parents[1] / "learning"
        rows = json.loads((root / "cambridge.json").read_bytes())
        by_word = {row["word"]: row for row in rows}
        young = {w for w, row in by_word.items() if row["level"] != "b1"}

        cat_items = {item["word"]: item for item in json.loads((root / "catalog.json").read_bytes())}
        baseline = set(cat_items) | set(json.loads((root / "fluent.json").read_bytes()))
        baseline_young = baseline & young
        self.assertEqual(len(baseline_young), 62)

        ill = json.loads((root / "illustrations.json").read_bytes())
        entries = ill["entries"]
        review = json.loads((root / "content-review.json").read_bytes())["art"]
        compat = json.loads((root / "young-art-main-v1.json").read_bytes())
        excluded = ill["excluded"]
        self.assertFalse(baseline_young & set(entries))
        self.assertFalse(baseline_young & set(excluded))
        self.assertFalse(set(entries) & set(excluded))
        self.assertEqual(baseline_young | set(entries) | set(excluded), young)
        self.assertEqual(len(baseline_young) + len(entries) + len(excluded), 1190)

        forbidden = (
            "arasaac", "ai-generated", "ai generated", "midjourney", "dall-e",
            "stable diffusion", "emoji", "twemoji", "openmoji", "noto emoji",
            "fluent emoji", "watermark", "shutterstock", "istock", "dreamstime",
            "123rf", "alamy", "getty",
        )
        cat_attrs = ill.get("catalog_attributions", {})
        self.assertEqual(set(cat_attrs), set(cat_items))
        for label, mapping in (("catalog", cat_attrs), ("entries", entries)):
            for word, meta in mapping.items():
                self.assertTrue(meta.get("reviewed"), f"Unreviewed {label} entry: {word}")
                for field in ("image", "part_of_speech", "source", "author", "license", "source_url"):
                    self.assertTrue(meta.get(field), f"Missing {field} for {label}:{word}")
                self.assertIn(meta["part_of_speech"], ("noun", "verb", "adjective", "adverb"))
                lic_low = meta["license"].lower()
                self.assertFalse(any(bad in lic_low for bad in ("non-commercial", "noncommercial", "-nc", "by-nc", "-nd", "by-nd")))
                joined = f"{meta['source']} {meta['author']} {meta['source_url']}".lower()
                self.assertFalse(any(term in joined for term in forbidden), f"Forbidden marker in {label}:{word}: {joined}")
                if label == "entries":
                    active = review.get(word, {"image": meta["image"]})["image"]
                    if word in compat:
                        self.assertEqual(compat[word]["previous"], active)
                        active = compat[word]["image"]
                    self.assertEqual(by_word[word].get("image"), active)
                    self.assertEqual(by_word[word].get("part_of_speech"), meta["part_of_speech"] if active else None)
                else:
                    self.assertEqual(cat_items[word]["image"], meta["image"])
                    disk_sha = hashlib.sha256((root / meta["image"]).read_bytes()).hexdigest()
                    self.assertEqual(meta.get("sha256"), disk_sha)

        spec = importlib.util.spec_from_file_location("import_pdf", root / "import_pdf.py")
        import_pdf = importlib.util.module_from_spec(spec)
        sys.path.insert(0, str(root))
        try:
            spec.loader.exec_module(import_pdf)
        finally:
            sys.path.pop(0)
        level_code = {"starters": "S", "movers": "M", "flyers": "F"}
        young_txt = "\n".join(
            f"{row['word']} n {level_code[row['level']]}"
            for row in rows if row["level"] != "b1"
        )
        b1_txt = "\n".join(
            f"{row['word']} (n)"
            for row in rows if row["level"] == "b1" or row.get("b1")
        )
        reimported = {row["word"]: row for row in import_pdf.catalog(young_txt, b1_txt)}
        self.assertEqual(len(reimported), len(by_word))
        self.assertEqual(reimported, by_word)

    def test_reviewed_meanings_and_picture_examples(self):
        root = Path(__file__).parents[1] / "learning"
        rows = {r["word"]: r for r in json.loads((root / "cambridge.json").read_bytes())}
        study = Learning(root / "cambridge.json")
        self.assertEqual(len(rows), 2890)
        self.assertEqual({w for w, row in rows.items() if not row.get("meaning")}, {"spite", "suprising"})
        self.assertEqual(study.details["initial"], "chữ cái đầu (của tên hoặc một từ)")
        self.assertEqual(study.details["solve"], "giải; giải quyết")
        self.assertEqual(study.details["sun"], "mặt trời")
        self.assertNotEqual(rows["sun"]["image"], "art/123.png")
        self.assertNotIn("image", rows["dark"])
        self.assertNotIn("image", rows["player"])
        for seed in range(30):
            rstate = random.getstate()
            try:
                random.seed(seed)
                q = study.lesson({}, 100000, "b1")
                self.assertTrue(all(word in rows for word, _ in q["answers"]))
            finally:
                random.setstate(rstate)

    def test_cambridge_lesson_stress_and_confusion_groups(self):
        root = Path(__file__).parents[1] / "learning"
        study = Learning(root / "cambridge.json")
        young = study.bank("young")
        img_to_word = {img: word for word, img in young.items() if img}

        state = random.getstate()
        try:
            random.seed(42)
            seen_kinds = set()
            for _ in range(200):
                lesson = study.lesson({}, 100000, "young")
                self.assertEqual(len(lesson["questions"]), 10)
                self.assertLess(len(json.dumps(lesson["questions"])), 16_384)
                for q, (word, _) in zip(lesson["questions"], lesson["answers"]):
                    seen_kinds.add(q["kind"])
                    for path in q.get("options", []) + [q.get("image", "")]:
                        if path.startswith("art/"):
                            self.assertTrue(q["captions"][path])
                    if "options" in q:
                        self.assertEqual(len(set(q["options"])), len(q["options"]))
                    if q["kind"] in ("word_image", "image_word"):
                        excl = {word}.union(*(g for g in CONFUSION_GROUPS if word in g))
                        opt_words = (
                            [img_to_word[opt] for opt in q["options"]]
                            if q["kind"] == "word_image" else q["options"]
                        )
                        for other in opt_words:
                            if other != word:
                                self.assertNotIn(other, excl)
                    elif q["kind"] == "pairs":
                        pair_words = q["words"]
                        for i, wi in enumerate(pair_words):
                            excl = {wi}.union(*(g for g in CONFUSION_GROUPS if wi in g))
                            for j, wj in enumerate(pair_words):
                                if i != j:
                                    self.assertNotIn(wj, excl)
            self.assertEqual(seen_kinds, set(KINDS))

            random.seed(1)
            progress = {}
            covered = set()
            run_kinds = set()
            for _ in range(119):
                lesson = study.lesson(progress, 100000, "young")
                covered.update(w for w, _ in lesson["answers"])
                run_kinds.update(q["kind"] for q in lesson["questions"])
                answers = [exp for _, exp in lesson["answers"]]
                advance(progress, lesson["answers"], answers, 100000)
            self.assertEqual(covered, set(young))
            self.assertEqual(run_kinds, set(KINDS))
        finally:
            random.setstate(state)



class PartOfSpeechTests(unittest.TestCase):
    def test_young_pos_covers_catalog_and_reaches_lesson(self):
        root = Path(__file__).resolve().parent.parent / "learning"
        rows = json.loads((root / "cambridge.json").read_text(encoding="utf8"))
        pos = json.loads((root / "young-pos.json").read_text(encoding="utf8"))
        vi = json.loads((root / "young-vi.json").read_text(encoding="utf8"))
        self.assertEqual(set(pos), set(vi))
        self.assertEqual({r["word"]: r["pos"] for r in rows if r["level"] != "b1" and "pos" in r}, pos)
        learning = Learning(Path(tempfile.mkdtemp()))
        learning.load(json.dumps(rows))
        self.assertEqual(learning.pos["about"], "giới từ")
        self.assertEqual(learning.pos["cross"], "danh từ, động từ")
        with self.assertRaises(ValueError):
            Learning.parse(json.dumps([{"word": "about", "level": "starters", "pos": ["xyz"]}]))

    def test_senses_match_pos_and_flat_meaning(self):
        root = Path(__file__).resolve().parent.parent / "learning"
        senses = json.loads((root / "young-sense.json").read_text(encoding="utf8"))
        pos = json.loads((root / "young-pos.json").read_text(encoding="utf8"))
        rows = {r["word"]: r for r in json.loads((root / "cambridge.json").read_text(encoding="utf8"))}
        for word, by_pos in senses.items():
            self.assertTrue(set(by_pos) <= set(pos[word]), word)
            self.assertEqual(rows[word]["senses"], by_pos)
            self.assertLessEqual(len(rows[word]["meaning"]), 120)
        self.assertEqual(senses["watch"], {"n": "đồng hồ đeo tay", "v": "xem, theo dõi"})
