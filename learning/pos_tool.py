"""Tạo learning/young-pos.json (từ loại chính thức Cambridge) và ghép trường `pos` vào cambridge.json.
Chạy: python3 learning/pos_tool.py young.pdf   (cần Poppler). Không có PDF: chạy không tham số để chỉ ghép/kiểm tra."""
import json
from pathlib import Path
import sys

import import_pdf

ROOT = Path(__file__).parent
LABELS = {"n": "danh từ", "v": "động từ", "adj": "tính từ", "adv": "trạng từ", "prep": "giới từ",
          "pron": "đại từ", "det": "từ hạn định", "conj": "liên từ", "excl": "thán từ",
          "int": "từ để hỏi", "poss": "từ sở hữu", "dis": "từ nối lời nói"}

if __name__ == "__main__":
    vi = json.loads((ROOT / "young-vi.json").read_text(encoding="utf8"))
    path = ROOT / "young-pos.json"
    if len(sys.argv) > 1:
        pos = import_pdf.young_pos(import_pdf.extract(sys.argv[1], 23, 30, "A2 Flyers alphabetic vocabulary list"))
        missing = sorted(set(vi) - set(pos))
        if missing:
            print("Thiếu từ loại:", missing)
        path.write_text(json.dumps({w: pos[w] for w in sorted(vi) if w in pos}, ensure_ascii=False, indent=2) + "\n", encoding="utf8")
    pos = json.loads(path.read_text(encoding="utf8"))
    assert set(pos) == set(vi), sorted(set(vi) ^ set(pos))
    assert all(c in LABELS for codes in pos.values() for c in codes)
    rows = json.loads((ROOT / "cambridge.json").read_text(encoding="utf8"))
    for row in rows:
        if row["word"] in pos:
            row["pos"] = pos[row["word"]]
    (ROOT / "cambridge.json").write_text("[\n" + ",\n".join(json.dumps(r, ensure_ascii=False) for r in rows) + "\n]\n")
    print(len(pos), "từ có từ loại")
