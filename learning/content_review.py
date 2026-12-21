"""Apply explicit, reviewed content fixes without recycling an existing image URL."""
from __future__ import annotations

import argparse
import csv
import hashlib
import json
from pathlib import Path
import re

ROOT = Path(__file__).resolve().parent
REVIEW = ROOT / "content-review.json"
B1 = ROOT / "b1-reviewed-vi.tsv"
OUTPUT = ROOT / "cambridge.json"
ART_PATH = re.compile(r"art/[0-9]{3,5}\.png")


def load_review():
    return json.loads(REVIEW.read_text(encoding="utf-8")) if REVIEW.exists() else {"art": {}, "young_meanings": {}}


def intended_image(word, original, review=None):
    rule = (review if review is not None else load_review())["art"].get(word)
    if not rule:
        return original
    if rule["previous"] != original:
        raise ValueError(f"Stale illustration decision for {word}: {original} != {rule['previous']}")
    return rule["image"]


def reviewed_b1():
    if not B1.exists():
        return {}
    result = {}
    with B1.open(encoding="utf-8", newline="") as f:
        for row in csv.DictReader(f, delimiter="\t"):
            w, pos, meaning = row["word"], row["pos"], row["meaning"]
            if w in result or not re.fullmatch(r"[a-z]{2,24}", w) or not 1 <= len(meaning.strip()) <= 120:
                raise ValueError(f"Invalid B1 review: {w}")
            if pos not in ("n", "v", "adj", "adv", "prep", "pron", "det", "conj", "excl"):
                raise ValueError(f"Invalid B1 part of speech: {w}/{pos}")
            result[w] = (pos, meaning)
    return result


def apply_review(rows):
    by_word = {r["word"]: r for r in rows}
    decisions = load_review()
    b1 = reviewed_b1()
    v1_path = ROOT / "young-art-v1.json"
    legacy_path = ROOT / "young-art-main-v1.json"
    v1 = json.loads(v1_path.read_text(encoding="utf-8")) if v1_path.exists() else {}
    legacy = json.loads(legacy_path.read_text(encoding="utf-8")) if legacy_path.exists() else {}
    if set(legacy) - set(v1):
        raise ValueError("Compatibility map contains words outside reviewed artwork")
    # Undo only our own previous publication mapping before reapplying the reviewed source.
    for word, rule in legacy.items():
        row = by_word[word]
        if row.get("image") == rule["image"]:
            row["image"] = rule["previous"]
    if (set(decisions["art"]) | set(decisions["young_meanings"]) | set(b1)) - set(by_word):
        raise ValueError("Review contains words outside the catalog")
    for word, (pos, meaning) in b1.items():
        row = by_word[word]
        if row["level"] != "b1":
            raise ValueError(f"B1-only review targets a Young Learners word: {word}")
        row.update(meaning=meaning, pos=[pos])
    for word, meaning in decisions["young_meanings"].items():
        row = by_word[word]
        if row["level"] == "b1" or not 1 <= len(meaning.strip()) <= 120:
            raise ValueError(f"Invalid Young Learners review: {word}")
        row["meaning"] = meaning
    for word, rule in decisions["art"].items():
        row = by_word[word]
        previous, image = rule["previous"], rule["image"]
        if row.get("image", "") not in (previous, image or ""):
            raise ValueError(f"Stale illustration decision for {word}: {row.get('image')}")
        if image:
            if not ART_PATH.fullmatch(image) or previous == image or not (ROOT / image).is_file():
                raise ValueError(f"Invalid replacement image: {word} -> {image}")
            row["image"] = image
        else:
            row.pop("image", None)
            row.pop("part_of_speech", None)
        if not row.get("meaning"):
            raise ValueError(f"Illustrated or text-only conversion needs a meaning: {word}")
    for word, meta in v1.items():
        row = by_word[word]
        if (row["level"] not in ("starters", "movers", "flyers") or not row.get("image")
                or not re.fullmatch(r"art/20[0-9]{3}\.png", meta["image"])
                or not (ROOT / meta["image"]).is_file()):
            raise ValueError(f"Invalid v1 illustration: {word}")
        row["young_art"] = meta
        if word in legacy:
            rule = legacy[word]
            if ("sentence" in meta or row["image"] != rule["previous"]
                    or not re.fullmatch(r"art/21[0-9]{3}\.png", rule["image"])):
                raise ValueError(f"Invalid stable illustration map: {word}")
            data = (ROOT / rule["image"]).read_bytes()
            if not 0 < len(data) <= 65536 or hashlib.sha256(data).hexdigest() != rule["sha256"]:
                raise ValueError(f"Invalid stable illustration payload: {word}")
            row["image"] = rule["image"]
    images = [row.get("image") for row in rows if row.get("image")]
    if len(images) != len(set(images)):
        raise ValueError("Reused illustration path")
    return rows


def main():
    args = argparse.ArgumentParser()
    args.add_argument("--check", action="store_true")
    options = args.parse_args()
    before = OUTPUT.read_text(encoding="utf-8")
    rows = apply_review(json.loads(before))
    after = "[\n" + ",\n".join(json.dumps(row, ensure_ascii=False) for row in rows) + "\n]\n"
    if options.check:
        if before != after:
            raise SystemExit("Catalog differs from reviewed content")
    else:
        OUTPUT.write_text(after, encoding="utf-8")
    review = load_review()
    print(f"{len(rows)} rows; {sum(bool(r.get('meaning')) for r in rows)} with meaning; "
          f"{sum(bool(r.get('image')) for r in rows)} with image; "
          f"{sum(bool(x['image']) for x in review['art'].values())} image replacements; "
          f"{sum(not x['image'] for x in review['art'].values())} text-only conversions; "
          f"{len(reviewed_b1())} reviewed B1-only meanings")


if __name__ == "__main__":
    main()
