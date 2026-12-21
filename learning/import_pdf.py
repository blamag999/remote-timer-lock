"""Run with the Cambridge Young Learners 2025 and B1 August 2025 PDFs, in that order."""
import json
from pathlib import Path
import re
import subprocess
import sys

from content_review import apply_review

ROOT = Path(__file__).parent


def extract(path, start, end, marker):
    text = subprocess.check_output(["pdftotext", "-raw", "-f", str(start), "-l", str(end),
                                    path, "-"], encoding="utf8")
    if marker not in text:
        raise ValueError("Unexpected PDF edition or page range")
    return text


CODES = "n|v|adj|adv|det|dis|int|poss|prep|pron|conj|excl"


def clean_young(young):
    young = re.sub(r"(?<= [SMF]) ", "\n", young)
    young = young.replace("businessman/woman", "businessman/businesswoman")
    young = young.replace("blond(e)", "blond/blonde").replace("stair(s)", "stair/stairs").replace("sweet(s)", "sweet/sweets")
    young = re.sub(r"\([^()]*\)", "", young)
    return young.replace("dear \nadj F", "dear adj F").replace("left  adj +\nn F", "left adj + n F")


def young_pos(young):
    """word -> danh sách mã từ loại chính thức của Cambridge (giữ thứ tự, không trùng)."""
    pos = {}
    for line in clean_young(young).splitlines():
        match = re.fullmatch(r"([a-zA-Z/]+) +((?:%s)\b.*) ([SMF])" % CODES, line)
        if match:
            codes = re.findall(r"\b(%s)\b" % CODES, match.group(2))
            for word in match.group(1).split("/"):
                if re.fullmatch("[a-z]{2,24}", word):
                    merged = pos.setdefault(word, [])
                    merged.extend(c for c in codes if c not in merged)
    return pos


def catalog(young, preliminary):
    levels = dict(S="starters", M="movers", F="flyers")
    rows = {}
    young = clean_young(young)
    for line in young.splitlines():
        match = re.fullmatch(r"([a-zA-Z/]+) +(n|v|adj|adv|det|dis|int|poss|prep|pron|conj|excl)\b.* ([SMF])", line)
        if match:
            head, _, code = match.groups()
            for word in head.split("/"):
                if not re.fullmatch("[a-z]{2,24}", word):
                    continue
                level = levels[code]
                if word not in rows or list(levels.values()).index(level) < list(levels.values()).index(rows[word]["level"]):
                    rows[word] = dict(word=word, level=level)
    preliminary = preliminary.replace("dinner (n) dinosaur", "dinner (n)\ndinosaur")
    preliminary = preliminary.replace("\n(n) ", " (n)\n")
    for line in preliminary.splitlines():
        if " (" not in line:
            continue
        head = line.split(" (", 1)[0]
        for token in head.split("/"):
            for word in (re.sub(r"\([a-z]+\)", "", token), token.replace("(", "").replace(")", "")):
                if re.fullmatch("[a-z]{2,24}", word):
                    rows.setdefault(word, dict(word=word, level="b1"))["b1"] = True
    for item in json.loads((ROOT / "catalog.json").read_text()):
        if item["word"] in rows:
            rows[item["word"]].update({k: item[k] for k in ("meaning", "image", "part_of_speech")})
    meanings = json.loads((ROOT / "young-vi.json").read_text(encoding="utf8"))
    if set(meanings) != {w for w, entry in rows.items() if entry["level"] != "b1"}:
        raise ValueError("Young Learners vocabulary changed. Review young-vi.json.")
    for word, meaning in meanings.items():
        rows[word]["meaning"] = meaning
    pos = json.loads((ROOT / "young-pos.json").read_text(encoding="utf8"))
    if set(pos) != set(meanings):
        raise ValueError("young-pos.json must cover the same words as young-vi.json")
    for word, codes in pos.items():
        rows[word]["pos"] = codes
    senses = json.loads((ROOT / "young-sense.json").read_text(encoding="utf8"))
    for word, by_pos in senses.items():
        rows[word]["senses"] = by_pos
    icons = json.loads((ROOT / "fluent.json").read_text())
    for word, image in icons.items():
        rows[word].update(image=image, part_of_speech={"correct": "adjective", "down": "adverb",
                                                      "love": "verb"}.get(word, "noun"))
    ill_path = ROOT / "illustrations.json"
    if ill_path.exists():
        ill = json.loads(ill_path.read_text(encoding="utf8"))
        for word, meta in ill.get("entries", {}).items():
            if word in rows and meta.get("reviewed"):
                existing_img = rows[word].get("image")
                if existing_img and existing_img != meta["image"]:
                    raise ValueError(f"Illustration collision for {word}: {existing_img} vs {meta['image']}")
                rows[word].update(image=meta["image"], part_of_speech=meta["part_of_speech"])
    if len(rows) < 2500 or sum(r["level"] != "b1" for r in rows.values()) < 800:
        raise ValueError("Incomplete extraction")
    return apply_review([rows[w] for w in sorted(rows)])


if __name__ == "__main__":
    rows = catalog(extract(sys.argv[1], 23, 30, "A2 Flyers alphabetic vocabulary list"),
                   extract(sys.argv[2], 4, 40, "B1 Preliminary"))
    (ROOT / "cambridge.json").write_text("[\n" + ",\n".join(json.dumps(row, ensure_ascii=False)
                                        for row in rows) + "\n]\n")
