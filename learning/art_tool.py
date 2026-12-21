#!/usr/bin/env python3
"""Reusable illustration curation, optimization, deduplication, and audit tool
for Timer Lock Learning (Cambridge Starters + Movers + Flyers).
"""

from __future__ import annotations

import argparse
import concurrent.futures
import gzip
import hashlib
import html
import io
import json
import os
import re
import shutil
import socket
import subprocess
import sys
import tarfile
import time
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path
from typing import Any

from PIL import Image, ImageChops, ImageDraw, ImageFont, ImageOps

if hasattr(sys.stdout, "reconfigure"):
    sys.stdout.reconfigure(line_buffering=True)
    sys.stderr.reconfigure(line_buffering=True)

_ORIG_GETADDRINFO = socket.getaddrinfo


def _ipv4_first_getaddrinfo(host, port, family=0, type=0, proto=0, flags=0):
    res = _ORIG_GETADDRINFO(host, port, family, type, proto, flags)
    v4 = [r for r in res if r[0] == socket.AF_INET]
    return v4 if v4 else res


socket.getaddrinfo = _ipv4_first_getaddrinfo

ROOT = Path(__file__).resolve().parent
REPO_ROOT = ROOT.parent
ART_DIR = ROOT / "art"
CAMBRIDGE_PATH = ROOT / "cambridge.json"
CATALOG_PATH = ROOT / "catalog.json"
FLUENT_PATH = ROOT / "fluent.json"
GROUPS_PATH = ROOT / "word_groups.json"
ILLUSTRATIONS_PATH = ROOT / "illustrations.json"
ATTRIBUTIONS_PATH = ROOT / "ATTRIBUTIONS.md"

WORK_DIR = REPO_ROOT / ".learning-art-work"
CACHE_DIR = WORK_DIR / "cache"
ICONIFY_DIR = CACHE_DIR / "iconify"
MULBERRY_DIR = CACHE_DIR / "mulberry-symbols"
GCOMPRIS_DIR = CACHE_DIR / "gcompris-data"
QUERY_CACHE_DIR = CACHE_DIR / "queries"
DOWNLOAD_CACHE_DIR = CACHE_DIR / "downloads"
STAGED_DIR = WORK_DIR / "staged"
SHEETS_DIR = WORK_DIR / "sheets"
STATE_PATH = WORK_DIR / "state.json"

USER_AGENT = "TimerLockLearningCurator/1.0 (https://github.com/blamag999/remote-timer-lock)"
CARD_BG = (250, 251, 253)  # #FAFBFD crisp light background for dark #0c1825 Android UI
ANDROID_BG = (12, 24, 37)  # #0c1825 preview frame
MAX_BYTES = 60_000         # strictly under 64 KB (65,536 B) and 64,000 B
MAX_DIM = 640

ICONIFY_PACKS = {
    "fluent-color": {
        "npm": "@iconify-json/fluent-color",
        "license": "MIT",
        "author": "Microsoft Corporation",
        "url": "https://github.com/microsoft/fluentui-system-icons",
    },
    "flat-color-icons": {
        "npm": "@iconify-json/flat-color-icons",
        "license": "MIT",
        "author": "Icons8",
        "url": "https://github.com/icons8/flat-color-icons",
    },
    "meteocons": {
        "npm": "@iconify-json/meteocons",
        "license": "MIT",
        "author": "Bas Milius",
        "url": "https://github.com/basmilius/weather-icons",
    },
    "streamline-color": {
        "npm": "@iconify-json/streamline-color",
        "license": "CC BY 4.0",
        "author": "Streamline (Webalys)",
        "url": "https://www.streamlinehq.com",
    },
    "streamline-plump-color": {
        "npm": "@iconify-json/streamline-plump-color",
        "license": "CC BY 4.0",
        "author": "Streamline (Webalys)",
        "url": "https://www.streamlinehq.com",
    },
    "streamline-ultimate-color": {
        "npm": "@iconify-json/streamline-ultimate-color",
        "license": "CC BY 4.0",
        "author": "Streamline (Webalys)",
        "url": "https://www.streamlinehq.com",
    },
    "streamline-kameleon-color": {
        "npm": "@iconify-json/streamline-kameleon-color",
        "license": "CC BY 4.0",
        "author": "Streamline (Webalys)",
        "url": "https://www.streamlinehq.com",
    },
}

SOURCE_CATALOG = {
    "art4apps-gcompris": {
        "name": "Art4Apps / GCompris Vocabulary Illustrations",
        "license": "CC BY-SA 3.0",
        "author": "Art4Apps Project (upscaled by KDE GCompris)",
        "url": "https://invent.kde.org/education/gcompris-data/-/tree/master/words/words-webp",
        "notes": "Hand-drawn educational children's illustrations originally by Art4Apps under CC BY-SA 3.0, maintained by GCompris.",
    },
    "mulberry": {
        "name": "Mulberry Symbols",
        "license": "CC BY-SA 4.0",
        "author": "Steve Lee / Straight Street (Mulberry Symbols)",
        "url": "https://github.com/mulberrysymbols/mulberry-symbols",
        "notes": "Open educational SVG communication symbol set under CC BY-SA 4.0.",
    },
    "fluent-color": {
        "name": "Microsoft Fluent Color Icons",
        "license": "MIT",
        "author": "Microsoft Corporation",
        "url": "https://github.com/microsoft/fluentui-system-icons",
        "notes": "Vector color icons via @iconify-json/fluent-color.",
    },
    "flat-color-icons": {
        "name": "Flat Color Icons",
        "license": "MIT",
        "author": "Icons8",
        "url": "https://github.com/icons8/flat-color-icons",
        "notes": "Flat vector color icons via @iconify-json/flat-color-icons.",
    },
    "meteocons": {
        "name": "Meteocons Weather Icons",
        "license": "MIT",
        "author": "Bas Milius",
        "url": "https://github.com/basmilius/weather-icons",
        "notes": "Vector weather icons via @iconify-json/meteocons.",
    },
    "streamline-color": {
        "name": "Streamline Color Icons",
        "license": "CC BY 4.0",
        "author": "Streamline (Webalys)",
        "url": "https://www.streamlinehq.com",
        "notes": "Vector color icons via @iconify-json/streamline-color.",
    },
    "streamline-plump-color": {
        "name": "Streamline Plump Color Icons",
        "license": "CC BY 4.0",
        "author": "Streamline (Webalys)",
        "url": "https://www.streamlinehq.com",
        "notes": "Rounded vector color icons via @iconify-json/streamline-plump-color.",
    },
    "streamline-ultimate-color": {
        "name": "Streamline Ultimate Color Icons",
        "license": "CC BY 4.0",
        "author": "Streamline (Webalys)",
        "url": "https://www.streamlinehq.com",
        "notes": "Detailed vector color icons via @iconify-json/streamline-ultimate-color.",
    },
    "streamline-kameleon-color": {
        "name": "Streamline Kameleon Color Icons",
        "license": "CC BY 4.0",
        "author": "Streamline (Webalys)",
        "url": "https://www.streamlinehq.com",
        "notes": "Playful flat vector icons via @iconify-json/streamline-kameleon-color.",
    },
    "openclipart": {
        "name": "Openclipart",
        "license": "CC0 1.0",
        "author": "Openclipart contributors (per-asset artist recorded)",
        "url": "https://openclipart.org",
        "notes": "CC0 1.0 Public Domain SVG clipart drawn by community artists.",
    },
    "wikimedia": {
        "name": "Wikimedia Commons",
        "license": "CC0 / Public Domain / CC BY / CC BY-SA (per-file verified)",
        "author": "Wikimedia Commons contributors (per-file artist recorded)",
        "url": "https://commons.wikimedia.org",
        "notes": "Educational SVG illustrations and real photographs verified via MediaWiki extmetadata.",
    },
    "openverse": {
        "name": "Openverse",
        "license": "CC0 / PDM / CC BY / CC BY-SA (per-file verified)",
        "author": "Openverse indexed creators (per-file creator recorded)",
        "url": "https://openverse.org",
        "notes": "Open-licensed illustrations and photographs filtered to commercial-safe CC0/PDM/CC-BY/CC-BY-SA.",
    },
}

FORBIDDEN_TERMS = (
    "ai-generated", "ai generated", "midjourney", "dall-e", "dalle", "stable diffusion",
    "firefly", "ideogram", "leonardo.ai", "chatgpt", "imagen", "flux ", "picom ai",
    "withicons", "emoji", "twemoji", "openmoji", "noto color emoji", "noto emoji",
    "fluent emoji", "fxemoji", "joypixels", "emojione", "blobmoji",
    "shutterstock", "getty", "istock", "alamy", "dreamstime", "123rf",
    "depositphotos", "vecteezy", "freepik", "watermark",
)

GROUP_ORDER = [
    "01_animals",
    "02_food_drink",
    "03_household",
    "04_school",
    "05_transport",
    "06_clothes_body",
    "07_nature_weather",
    "08_jobs_places",
    "09_sports_activities",
    "10_verbs_adj_other",
]

GROUP_TITLES = {
    "01_animals": "Động vật",
    "02_food_drink": "Trái cây, thực phẩm, đồ uống",
    "03_household": "Đồ dùng gia đình",
    "04_school": "Đồ dùng học tập",
    "05_transport": "Phương tiện giao thông",
    "06_clothes_body": "Quần áo và bộ phận cơ thể",
    "07_nature_weather": "Thiên nhiên, thời tiết",
    "08_jobs_places": "Nghề nghiệp và địa điểm",
    "09_sports_activities": "Thể thao và hoạt động",
    "10_verbs_adj_other": "Động từ, tính từ và các nhóm còn lại",
}


def ensure_dirs() -> None:
    for d in (ART_DIR, WORK_DIR, CACHE_DIR, ICONIFY_DIR, QUERY_CACHE_DIR, DOWNLOAD_CACHE_DIR, STAGED_DIR, SHEETS_DIR):
        d.mkdir(parents=True, exist_ok=True)


def load_json(path: Path, default: Any = None) -> Any:
    if not path.exists():
        return default
    return json.loads(path.read_text(encoding="utf8"))


def save_json_atomic(path: Path, data: Any, indent: int | None = 2) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    tmp = path.with_suffix(path.suffix + ".tmp")
    text = json.dumps(data, ensure_ascii=False, indent=indent) + "\n"
    tmp.write_text(text, encoding="utf8")
    tmp.replace(path)


def baseline_words() -> dict[str, str]:
    """Return the immutable 64 baseline image mappings from catalog.json and fluent.json."""
    out: dict[str, str] = {}
    for item in load_json(CATALOG_PATH, []):
        out[item["word"]] = item["image"]
    for word, img in load_json(FLUENT_PATH, {}).items():
        out[word] = img
    return out


def young_vocab() -> dict[str, dict[str, Any]]:
    rows = load_json(CAMBRIDGE_PATH, [])
    return {r["word"]: r for r in rows if r.get("level") != "b1"}


def load_illustrations() -> dict[str, Any]:
    data = load_json(ILLUSTRATIONS_PATH)
    if data is None:
        data = {
            "version": 1,
            "next_code": 201,
            "rejected_sources": {
                "arasaac": {
                    "license": "CC BY-NC-SA 4.0",
                    "reason": "Non-Commercial (NC) restriction; replaced with commercial-safe CC0/MIT/CC-BY/CC-BY-SA educational sources.",
                },
                "emoji_sets": {
                    "sets": ["Twemoji", "OpenMoji", "Noto Color Emoji", "Fluent Emoji"],
                    "reason": "Explicitly prohibited by project rules.",
                },
            },
            "sources": SOURCE_CATALOG,
            "entries": {},
            "excluded": {},
        }
        save_json_atomic(ILLUSTRATIONS_PATH, data)
    return data


def load_state() -> dict[str, Any]:
    ensure_dirs()
    data = load_json(STATE_PATH)
    if data is None:
        data = {"words": {}}
        save_json_atomic(STATE_PATH, data)
    return data


def http_get(url: str, timeout: int = 15, retries: int = 3) -> bytes:
    last_err: Exception | None = None
    for attempt in range(retries):
        try:
            req = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
            with urllib.request.urlopen(req, timeout=timeout) as resp:
                return resp.read()
        except urllib.error.HTTPError as e:
            last_err = e
            if e.code in (429, 500, 502, 503, 504) and attempt + 1 < retries:
                wait = (2 ** attempt) * 1.5
                time.sleep(wait)
                continue
            raise
        except Exception as e:
            last_err = e
            if attempt + 1 < retries:
                time.sleep(1.5 * (attempt + 1))
                continue
            raise
    raise RuntimeError(f"Failed GET {url}: {last_err}")


def is_forbidden_text(*texts: str) -> bool:
    joined = " ".join(t or "" for t in texts).lower()
    return any(term in joined for term in FORBIDDEN_TERMS)


def normalize_license(raw: str) -> str | None:
    if not raw:
        return None
    clean = re.sub(r"<[^>]+>", "", raw).strip()
    low = clean.lower()
    # Strictly block NC, ND, fair use, non-free, GFDL-only
    if any(bad in low for bad in ("noncommercial", "non-commercial", "-nc", "by-nc", "noderiv", "-nd", "by-nd", "fair use", "copyrighted", "all rights reserved", "unknown", "no license")):
        return None
    if low == "gfdl" or ("gfdl" in low and "cc" not in low and "public domain" not in low):
        return None
    if "cc0" in low or "zero" in low:
        return "CC0 1.0"
    if "pdm" in low or "public domain" in low or low == "pd":
        return "Public Domain"
    if low == "mit":
        return "MIT"
    m = re.search(r"cc[- ]by[- ]sa(?:[- ](\d\.\d))?", low)
    if m:
        ver = m.group(1) or "4.0"
        return f"CC BY-SA {ver}"
    m = re.search(r"cc[- ]by(?:[- ](\d\.\d))?", low)
    if m:
        ver = m.group(1) or "4.0"
        return f"CC BY {ver}"
    if "by-sa" in low:
        return "CC BY-SA 4.0"
    if low.startswith("by ") or low == "by":
        return "CC BY 4.0"
    return None


def compute_dhash(img: Image.Image) -> str:
    gray = img.convert("L").resize((9, 8), Image.Resampling.LANCZOS)
    px = list(gray.get_flattened_data() if hasattr(gray, "get_flattened_data") else gray.getdata())
    bits = 0
    for row in range(8):
        base = row * 9
        for col in range(8):
            bits = (bits << 1) | (1 if px[base + col] > px[base + col + 1] else 0)
    return f"{bits:016x}"


def hamming(hex_a: str, hex_b: str) -> int:
    return (int(hex_a, 16) ^ int(hex_b, 16)).bit_count()


def existing_art_hashes(exclude_word: str | None = None) -> tuple[dict[str, str], dict[str, str]]:
    """Return (sha256 -> label, dhash -> label) for all existing and approved art."""
    sha_map: dict[str, str] = {}
    dh_map: dict[str, str] = {}
    ill = load_illustrations()
    img_to_word = {v["image"]: w for w, v in ill["entries"].items()}
    for w, img in baseline_words().items():
        img_to_word.setdefault(img, w)

    for p in sorted(ART_DIR.glob("*.png")):
        rel = f"art/{p.name}"
        label = img_to_word.get(rel, rel)
        if exclude_word and label == exclude_word:
            continue
        raw = p.read_bytes()
        sha = hashlib.sha256(raw).hexdigest()
        sha_map[sha] = f"{label} ({rel})"
        try:
            with Image.open(p) as im:
                dh_map[compute_dhash(im)] = f"{label} ({rel})"
        except Exception:
            pass
    return sha_map, dh_map


# ---------------------------------------------------------------------------
# Cache initialization
# ---------------------------------------------------------------------------

def cmd_init_caches(_args: argparse.Namespace) -> None:
    ensure_dirs()
    # 1. Iconify JSON packages via npm registry tarballs
    for prefix, meta in ICONIFY_PACKS.items():
        out_json = ICONIFY_DIR / f"{prefix}.json"
        if out_json.exists() and out_json.stat().st_size > 1000:
            print(f"[cache] {prefix}: already cached ({out_json.stat().st_size} B)")
            continue
        pkg_meta = json.loads(http_get(f"https://registry.npmjs.org/{meta['npm']}/latest"))
        tar_url = pkg_meta["dist"]["tarball"]
        print(f"[cache] downloading {meta['npm']}@{pkg_meta['version']}...")
        tgz_bytes = http_get(tar_url, timeout=30)
        with tarfile.open(fileobj=io.BytesIO(tgz_bytes), mode="r:gz") as tf:
            member = tf.getmember("package/icons.json")
            raw = tf.extractfile(member).read()
            out_json.write_bytes(raw)
        print(f"[cache] saved {out_json} ({len(raw)} B)")

    # 2. Mulberry Symbols shallow git clone
    if not (MULBERRY_DIR / "EN").exists():
        print("[cache] cloning mulberrysymbols/mulberry-symbols (shallow)...")
        subprocess.run(
            ["git", "clone", "--depth=1", "https://github.com/mulberrysymbols/mulberry-symbols.git", str(MULBERRY_DIR)],
            check=True,
        )
    else:
        print(f"[cache] mulberry-symbols: already cloned ({len(list((MULBERRY_DIR / 'EN').glob('*.svg')))} SVGs)")

    # 3. GCompris content-en.json + gcompris-data sparse checkout of words/words-webp
    gc_content = CACHE_DIR / "gcompris-content-en.json"
    if not gc_content.exists():
        print("[cache] downloading GCompris content-en.json...")
        raw = http_get("https://invent.kde.org/education/gcompris/-/raw/master/src/activities/lang/resource/content-en.json")
        gc_content.write_bytes(raw)
    webp_dir = GCOMPRIS_DIR / "words" / "words-webp"
    if not webp_dir.exists():
        print("[cache] cloning gcompris-data words/words-webp (sparse shallow)...")
        subprocess.run(
            [
                "git", "clone", "--depth=1", "--filter=blob:none", "--sparse",
                "https://invent.kde.org/education/gcompris-data.git", str(GCOMPRIS_DIR),
            ],
            check=True,
        )
        subprocess.run(["git", "-C", str(GCOMPRIS_DIR), "sparse-checkout", "set", "words/words-webp"], check=True)
    else:
        print(f"[cache] gcompris-data/words/words-webp: already cloned ({len(list(webp_dir.glob('*.webp')))} WebPs)")


# ---------------------------------------------------------------------------
# Search providers
# ---------------------------------------------------------------------------

def load_iconify_index() -> dict[str, dict[str, Any]]:
    idx: dict[str, dict[str, Any]] = {}
    for prefix in ICONIFY_PACKS:
        p = ICONIFY_DIR / f"{prefix}.json"
        if p.exists():
            idx[prefix] = json.loads(p.read_text(encoding="utf8"))
    return idx


def load_gcompris_index() -> dict[str, Path]:
    webp_dir = GCOMPRIS_DIR / "words" / "words-webp"
    mapping: dict[str, Path] = {}
    if not webp_dir.exists():
        return mapping
    for p in webp_dir.glob("*.webp"):
        stem = p.stem.lower()
        mapping[stem] = p
        mapping[stem.replace("_", "")] = p
    gc_content = CACHE_DIR / "gcompris-content-en.json"
    if gc_content.exists():
        content = json.loads(gc_content.read_text(encoding="utf8"))
        for k, v in content.items():
            fn = k[:-4] + ".webp"
            p = webp_dir / fn
            if p.exists():
                mapping[v.lower()] = p
                mapping[v.lower().replace(" ", "")] = p
    return mapping


def load_mulberry_index() -> dict[str, list[Path]]:
    en_dir = MULBERRY_DIR / "EN"
    idx: dict[str, list[Path]] = {}
    if not en_dir.exists():
        return idx
    for p in sorted(en_dir.glob("*.svg")):
        stem = p.stem.lower()
        base = stem.split(",")[0].strip()
        variants = {
            base,
            re.sub(r"_[0-9]+[a-z]?$", "", base),
            base.replace("_", ""),
            re.sub(r"_[0-9]+[a-z]?$", "", base).replace("_", ""),
        }
        # Also handle "to_eat" / "eat,_to"
        if ",_to" in stem:
            v = stem.split(",_to")[0].strip()
            variants.add(v)
            variants.add(re.sub(r"_[0-9]+[a-z]?$", "", v))
        for v in variants:
            if v:
                idx.setdefault(v, [])
                if p not in idx[v]:
                    idx[v].append(p)
    return idx


def tokenize(s: str) -> list[str]:
    return [t for t in re.split(r"[^a-z0-9]+", s.lower()) if t]


def search_local_sources(
    word: str,
    query: str,
    group: str,
    gc_index: dict[str, Path],
    mul_index: dict[str, list[Path]],
    ico_index: dict[str, dict[str, Any]],
) -> list[dict[str, Any]]:
    candidates: list[dict[str, Any]] = []
    q_clean = re.sub(r"[^a-z0-9]+", " ", query.lower()).strip()
    q_tokens = set(tokenize(query))
    w_tokens = set(tokenize(word))
    terms = [word.lower()] + ([q_clean] if q_clean and q_clean != word.lower() else [])

    # 1. Art4Apps / GCompris (unified children's illustration set)
    for t in terms:
        for k in (t, t.replace(" ", "_"), t.replace(" ", "")):
            if k in gc_index:
                p = gc_index[k]
                candidates.append({
                    "source": "art4apps-gcompris",
                    "id": p.stem,
                    "title": p.stem,
                    "author": "Art4Apps Project / KDE GCompris",
                    "license": "CC BY-SA 3.0",
                    "url": f"local://{p}",
                    "page_url": f"https://invent.kde.org/education/gcompris-data/-/raw/master/words/words-webp/{p.name}",
                    "is_photo": False,
                    "is_vector": False,
                    "score": 95,
                })
                break

    # 2. Iconify collections (MIT / CC BY 4.0)
    # Prefer meteocons for weather words, fluent-color / streamline-color / flat-color-icons for objects/UI/food/transport
    pack_order = [
        "meteocons" if group == "07_nature_weather" else "streamline-color",
        "fluent-color",
        "streamline-plump-color",
        "flat-color-icons",
        "streamline-kameleon-color",
        "streamline-ultimate-color",
        "streamline-color" if group == "07_nature_weather" else "meteocons",
    ]
    seen_ico = set()
    for prefix in pack_order:
        if prefix in seen_ico or prefix not in ico_index:
            continue
        seen_ico.add(prefix)
        pack = ico_index[prefix]
        icons = pack.get("icons", {})
        aliases = pack.get("aliases", {})
        all_names = list(icons.keys()) + list(aliases.keys())
        meta = ICONIFY_PACKS[prefix]
        scored: list[tuple[int, str]] = []
        for name in all_names:
            clean_name = re.sub(r"-(16|20|24|28|32|48|flat|solid|color|filled|line)$", "", name)
            parts = set(clean_name.split("-"))
            if clean_name == word or name == word:
                score = 92
            elif clean_name == q_clean.replace(" ", "-"):
                score = 88
            elif word in parts and len(parts) <= 2:
                score = 78
            elif q_tokens and q_tokens <= parts and len(parts) <= 3:
                score = 72
            else:
                continue
            if prefix == "meteocons" and group == "07_nature_weather" and score >= 78:
                score += 10
            if prefix in ("fluent-color", "streamline-color", "streamline-plump-color") and score >= 88:
                score += 2
            scored.append((score, name))
        scored.sort(key=lambda x: (-x[0], len(x[1])))
        for score, name in scored[:3]:
            candidates.append({
                "source": prefix,
                "id": name,
                "title": name,
                "author": meta["author"],
                "license": meta["license"],
                "url": f"iconify://{prefix}/{name}",
                "page_url": meta["url"],
                "is_photo": False,
                "is_vector": True,
                "score": score,
            })

    # 3. Mulberry Symbols (CC BY-SA 4.0)
    mul_matches: list[Path] = []
    for t in terms:
        for k in (t, t.replace(" ", "_"), t.replace(" ", "")):
            for p in mul_index.get(k, []):
                if p not in mul_matches:
                    mul_matches.append(p)
    for p in mul_matches[:4]:
        stem = p.stem.lower()
        exact = stem.split(",")[0] in (word, q_clean.replace(" ", "_"))
        candidates.append({
            "source": "mulberry",
            "id": p.stem,
            "title": p.stem,
            "author": "Steve Lee (Mulberry Symbols)",
            "license": "CC BY-SA 4.0",
            "url": f"local://{p}",
            "page_url": f"https://github.com/mulberrysymbols/mulberry-symbols/blob/master/EN/{urllib.parse.quote(p.name)}",
            "is_photo": False,
            "is_vector": True,
            "score": 84 if exact else 75,
        })

    return candidates


def search_openclipart(query: str, refresh: bool = False) -> list[dict[str, Any]]:
    cache_file = QUERY_CACHE_DIR / ("oca_" + hashlib.md5(query.encode()).hexdigest() + ".json")
    if cache_file.exists() and not refresh:
        return json.loads(cache_file.read_text(encoding="utf8"))

    results: list[dict[str, Any]] = []
    try:
        url = f"https://openclipart.org/search/?query={urllib.parse.quote_plus(query)}"
        page = http_get(url, timeout=12).decode("utf8", "replace")
        seen_ids = set()
        q_tokens = set(tokenize(query))
        for cid, slug in re.findall(r'/detail/([0-9]+)/([a-zA-Z0-9_-]+)', page):
            if cid in seen_ids:
                continue
            seen_ids.add(cid)
            if is_forbidden_text(slug):
                continue
            slug_tokens = set(tokenize(slug))
            overlap = len(q_tokens & slug_tokens)
            score = 80 if q_tokens <= slug_tokens and len(slug_tokens) <= 4 else 65 + overlap * 5
            if "cartoon" in slug_tokens or "cute" in slug_tokens:
                score += 4
            results.append({
                "source": "openclipart",
                "id": cid,
                "title": slug.replace("-", " "),
                "author": "Openclipart Artist",
                "license": "CC0 1.0",
                "url": f"https://openclipart.org/download/{cid}",
                "page_url": f"https://openclipart.org/detail/{cid}/{slug}",
                "is_photo": False,
                "is_vector": True,
                "score": score,
            })
            if len(results) >= 6:
                break
        save_json_atomic(cache_file, results, indent=None)
    except Exception as e:
        print(f"  [openclipart warn] {query}: {e}", file=sys.stderr)

    return results


def search_wikimedia(query: str, prefer_vector: bool = True, refresh: bool = False) -> list[dict[str, Any]]:
    key = f"wm_{int(prefer_vector)}_{query}"
    cache_file = QUERY_CACHE_DIR / (hashlib.md5(key.encode()).hexdigest() + ".json")
    if cache_file.exists() and not refresh:
        return json.loads(cache_file.read_text(encoding="utf8"))

    results: list[dict[str, Any]] = []
    queries = [f"{query} filetype:drawing", f"{query} filetype:bitmap"] if prefer_vector else [f"{query} filetype:bitmap"]
    seen_titles = set()
    for sr in queries:
        try:
            params = urllib.parse.urlencode({
                "action": "query",
                "generator": "search",
                "gsrsearch": sr,
                "gsrnamespace": "6",
                "gsrlimit": "10",
                "prop": "imageinfo",
                "iiprop": "url|extmetadata|size|mime",
                "iiurlwidth": "384",
                "format": "json",
            })
            data = json.loads(http_get(f"https://commons.wikimedia.org/w/api.php?{params}", timeout=12))
            pages = data.get("query", {}).get("pages", {})
            for page in pages.values():
                title = page.get("title", "")
                if title in seen_titles:
                    continue
                seen_titles.add(title)
                ii = (page.get("imageinfo") or [{}])[0]
                mime = ii.get("mime", "")
                if mime not in ("image/svg+xml", "image/png", "image/jpeg", "image/webp"):
                    continue
                meta = ii.get("extmetadata", {})
                lic_raw = meta.get("LicenseShortName", {}).get("value", "")
                lic = normalize_license(lic_raw)
                if not lic:
                    continue
                artist_raw = meta.get("Artist", {}).get("value", "") or meta.get("Credit", {}).get("value", "")
                artist = re.sub(r"<[^>]+>", "", html.unescape(artist_raw)).strip()
                artist = re.sub(r"\s+", " ", artist)[:100] or "Wikimedia Commons contributor"
                desc_raw = meta.get("ObjectName", {}).get("value", "") or meta.get("ImageDescription", {}).get("value", "")
                desc = re.sub(r"<[^>]+>", "", html.unescape(desc_raw)).strip()[:120]
                cats = meta.get("Categories", {}).get("value", "")
                if is_forbidden_text(title, desc, cats, artist):
                    continue
                # Skip maps, flags, diagrams, charts, chemical formulas unless appropriate
                low_title = title.lower()
                if any(bad in low_title for bad in ("flag of ", "coat of arms", "locator map", "svg map", "logo", "emblem", "seal of", "diagram", "wikijunior")):
                    if "wikijunior" not in low_title:
                        continue
                is_vec = mime == "image/svg+xml"
                dl_url = ii.get("url") if is_vec else (ii.get("thumburl") or ii.get("url"))
                if not dl_url:
                    continue
                w = ii.get("width") or 0
                h = ii.get("height") or 0
                if not is_vec and (min(w, h) < 120 or max(w, h) / max(1, min(w, h)) > 2.2):
                    continue
                q_tokens = set(tokenize(query))
                t_tokens = set(tokenize(title))
                overlap = len(q_tokens & t_tokens)
                score = 68 + overlap * 4 + (8 if is_vec else 0)
                if "openclipart" in cats.lower():
                    score += 6
                results.append({
                    "source": "wikimedia",
                    "id": title,
                    "title": title.removeprefix("File:"),
                    "author": artist,
                    "license": lic,
                    "url": dl_url,
                    "page_url": ii.get("descriptionurl") or f"https://commons.wikimedia.org/wiki/{urllib.parse.quote(title.replace(' ', '_'))}",
                    "is_photo": mime in ("image/jpeg", "image/webp") and "svg" not in low_title,
                    "is_vector": is_vec,
                    "score": score,
                })
        except Exception as e:
            print(f"  [wikimedia warn] {sr}: {e}", file=sys.stderr)

    results.sort(key=lambda x: -x["score"])
    save_json_atomic(cache_file, results[:10], indent=None)
    return results[:10]


def search_openverse(query: str, refresh: bool = False) -> list[dict[str, Any]]:
    cache_file = QUERY_CACHE_DIR / ("ov_" + hashlib.md5(query.encode()).hexdigest() + ".json")
    if cache_file.exists() and not refresh:
        return json.loads(cache_file.read_text(encoding="utf8"))

    results: list[dict[str, Any]] = []
    for cat in ("illustration", "photograph"):
        try:
            params = urllib.parse.urlencode({
                "q": query,
                "license": "cc0,pdm,by,by-sa",
                "category": cat,
                "page_size": "6",
            })
            data = json.loads(http_get(f"https://api.openverse.org/v1/images/?{params}", timeout=12))
            for r in data.get("results", []):
                lic = normalize_license(f"{r.get('license', '')} {r.get('license_version', '')}")
                if not lic:
                    continue
                title = (r.get("title") or "").strip()
                creator = (r.get("creator") or "Openverse contributor").strip()[:100]
                tags = " ".join(t.get("name", "") for t in (r.get("tags") or []))
                if is_forbidden_text(title, creator, tags, r.get("url", "")):
                    continue
                img_url = r.get("thumbnail") or r.get("url")
                if not img_url:
                    continue
                score = 62 + (8 if cat == "illustration" else 0)
                results.append({
                    "source": "openverse",
                    "id": r.get("id", ""),
                    "title": title or query,
                    "author": creator,
                    "license": lic,
                    "url": img_url,
                    "page_url": r.get("foreign_landing_url") or r.get("url") or "https://openverse.org",
                    "is_photo": cat == "photograph",
                    "is_vector": False,
                    "score": score,
                })
        except Exception as e:
            print(f"  [openverse warn] {query} ({cat}): {e}", file=sys.stderr)

    save_json_atomic(cache_file, results[:8], indent=None)
    return results[:8]


def cmd_search(args: argparse.Namespace) -> None:
    ensure_dirs()
    groups = load_json(GROUPS_PATH, {})
    ill = load_illustrations()
    state = load_state()
    base = baseline_words()

    custom_queries: dict[str, str] = {}
    for q in args.query or []:
        if "=" in q:
            w, val = q.split("=", 1)
            custom_queries[w.strip()] = val.strip()

    target_words: list[str] = []
    if args.words:
        target_words = [w.strip() for w in args.words.split(",") if w.strip()]
    elif args.group:
        target_words = [w for w, meta in sorted(groups.items()) if meta["group"] == args.group]
    else:
        raise SystemExit("Specify --group or --words")

    # Skip baseline, already approved, or excluded
    todo: list[str] = []
    for w in target_words:
        if w in base or w in ill["entries"] or w in ill["excluded"]:
            continue
        wstate = state["words"].get(w, {})
        if not args.refresh and wstate.get("candidates") and not args.words:
            # Skip if already searched unless refreshing or targeted
            continue
        if groups.get(w, {}).get("exclude_hint") and not args.include_hinted:
            continue
        todo.append(w)

    if not todo:
        print("Nothing to search.")
        return

    gc_index = load_gcompris_index()
    mul_index = load_mulberry_index()
    ico_index = load_iconify_index()
    sources_wanted = set(args.sources.split(",")) if args.sources else {"local", "openclipart", "wikimedia", "openverse"}

    def search_one(w: str) -> tuple[str, list[dict[str, Any]]]:
        g = groups.get(w, {}).get("group", "10_verbs_adj_other")
        q = custom_queries.get(w) or groups.get(w, {}).get("search_hint") or w
        rejected_urls = {r["url"] for r in state["words"].get(w, {}).get("rejected", [])}
        cands: list[dict[str, Any]] = []

        if "local" in sources_wanted:
            cands.extend(search_local_sources(w, q, g, gc_index, mul_index, ico_index))

        # Query online sources only when local sources lack a strong match (>= 80) or when explicitly requested
        need_online = args.online or not any(c.get("score", 0) >= 80 for c in cands) or w in custom_queries
        if need_online:
            if "openclipart" in sources_wanted:
                cands.extend(search_openclipart(q, refresh=args.refresh))
            if "wikimedia" in sources_wanted:
                cands.extend(search_wikimedia(q, prefer_vector=True, refresh=args.refresh))
            if "openverse" in sources_wanted and len(cands) < 4:
                cands.extend(search_openverse(q, refresh=args.refresh))

        # Deduplicate by URL and remove previously rejected URLs
        dedup: list[dict[str, Any]] = []
        seen = set()
        for c in sorted(cands, key=lambda x: -x.get("score", 0)):
            if c["url"] in seen or c["url"] in rejected_urls:
                continue
            seen.add(c["url"])
            dedup.append(c)
        return w, dedup[:12]

    print(f"Searching {len(todo)} words (sources={sorted(sources_wanted)}, online={args.online})...")
    with concurrent.futures.ThreadPoolExecutor(max_workers=4) as pool:
        for w, cands in pool.map(search_one, todo):
            entry = state["words"].setdefault(w, {"status": "pending", "rejected": []})
            entry["candidates"] = cands
            if entry["status"] == "staged" and w in custom_queries:
                entry["status"] = "pending"
            entry["current_idx"] = 0
            print(f"  {w:18s} -> {len(cands)} candidates" + (f" (top: {cands[0]['source']}:{cands[0]['title']})" if cands else " (NONE)"))

    save_json_atomic(STATE_PATH, state)


# ---------------------------------------------------------------------------
# Rendering & Optimization
# ---------------------------------------------------------------------------

def render_iconify_svg(prefix: str, name: str, ico_index: dict[str, dict[str, Any]]) -> bytes:
    pack = ico_index[prefix]
    icons = pack.get("icons", {})
    aliases = pack.get("aliases", {})
    visited = set()
    cur = name
    transforms = {}
    while cur not in icons and cur in aliases and cur not in visited:
        visited.add(cur)
        al = aliases[cur]
        cur = al["parent"]
        for k in ("hFlip", "vFlip", "rotate"):
            if k in al:
                transforms.setdefault(k, al[k])
    data = icons[cur]
    w = data.get("width") or pack.get("width") or 24
    h = data.get("height") or pack.get("height") or 24
    left = data.get("left", 0)
    top = data.get("top", 0)
    body = data["body"]
    # Prefix IDs with hash if needed (single SVG so safe)
    svg = f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{left} {top} {w} {h}" width="512" height="512">{body}</svg>'
    return svg.encode("utf8")


def trim_uniform_or_alpha(im: Image.Image) -> Image.Image:
    im = im.convert("RGBA")
    alpha = im.getchannel("A")
    # Check if image has meaningful transparency
    extrema = alpha.getextrema()
    if extrema[0] < 245:
        bbox = alpha.point(lambda a: 255 if a > 10 else 0).getbbox()
        if bbox:
            return im.crop(bbox)
    # Otherwise trim uniform background color matching top-left pixel
    rgb = im.convert("RGB")
    bg = Image.new("RGB", rgb.size, rgb.getpixel((0, 0)))
    diff = ImageChops.difference(rgb, bg)
    bbox = diff.convert("L").point(lambda v: 255 if v > 12 else 0).getbbox()
    if bbox and (bbox[2] - bbox[0]) > 16 and (bbox[3] - bbox[1]) > 16:
        return im.crop(bbox)
    return im


def rasterize_and_optimize(raw: bytes, is_svg: bool, is_photo: bool, out_path: Path) -> tuple[int, int, int]:
    tmp_dir = WORK_DIR / "tmp"
    tmp_dir.mkdir(parents=True, exist_ok=True)
    stem = out_path.stem

    if is_svg:
        svg_file = tmp_dir / f"{stem}.svg"
        png_file = tmp_dir / f"{stem}_raw.png"
        svg_file.write_bytes(raw)
        subprocess.run(
            ["rsvg-convert", "-w", "512", "-h", "512", "--keep-aspect-ratio", "-o", str(png_file), str(svg_file)],
            check=True,
        )
        im = Image.open(png_file).convert("RGBA")
    else:
        im = Image.open(io.BytesIO(raw)).convert("RGBA")

    if not is_photo:
        im = trim_uniform_or_alpha(im)

    # Choose target dimensions preserving exact aspect ratio
    sizes_to_try = [384, 320, 256, 224] if (is_photo or im.width > 360) else [288, 256, 224]
    if not is_photo and not is_svg and im.width >= 300:
        sizes_to_try = [320, 256, 224]

    for target_dim in sizes_to_try:
        if is_photo:
            # Keep natural aspect ratio, fit within target_dim x target_dim
            work = im.copy()
            work.thumbnail((target_dim, target_dim), Image.Resampling.LANCZOS)
            # Composite any alpha over clean white/card background
            canvas = Image.new("RGB", work.size, CARD_BG)
            canvas.paste(work, (0, 0), work)
        else:
            # Square light card (#FAFBFD) with ~8% padding, preserving exact aspect ratio
            pad = max(12, int(round(target_dim * 0.08)))
            inner = target_dim - 2 * pad
            work = im.copy()
            work.thumbnail((inner, inner), Image.Resampling.LANCZOS)
            canvas = Image.new("RGB", (target_dim, target_dim), CARD_BG)
            x = (target_dim - work.width) // 2
            y = (target_dim - work.height) // 2
            canvas.paste(work, (x, y), work)

        raw_card = tmp_dir / f"{stem}_card.png"
        canvas.save(raw_card, format="PNG")

        for q_range in ("75-92", "65-82", "50-72"):
            q_out = tmp_dir / f"{stem}_opt.png"
            res = subprocess.run(
                ["pngquant", "--force", f"--quality={q_range}", "--speed", "1", "--strip", "--output", str(q_out), str(raw_card)],
                capture_output=True,
            )
            target_png = q_out if res.returncode == 0 and q_out.exists() else raw_card
            subprocess.run(["optipng", "-o2", "-strip", "all", "-quiet", str(target_png)], check=False)
            size = target_png.stat().st_size
            if size <= MAX_BYTES:
                shutil.copy2(target_png, out_path)
                return canvas.width, canvas.height, size

    # Fallback: last attempt
    shutil.copy2(target_png, out_path)
    return canvas.width, canvas.height, out_path.stat().st_size


def fetch_candidate_bytes(cand: dict[str, Any], ico_index: dict[str, dict[str, Any]]) -> tuple[bytes, bool]:
    url = cand["url"]
    if url.startswith("local://"):
        p = Path(url.removeprefix("local://"))
        return p.read_bytes(), p.suffix.lower() == ".svg"
    if url.startswith("iconify://"):
        prefix, name = url.removeprefix("iconify://").split("/", 1)
        return render_iconify_svg(prefix, name, ico_index), True

    if cand.get("source") == "openclipart" and cand.get("author") == "Openclipart Artist" and cand.get("page_url"):
        try:
            dhtml = http_get(cand["page_url"], timeout=10).decode("utf8", "replace")
            m_art = re.search(r'by\s+<a[^>]+href="/artist/[^"]+"[^>]*>([^<]+)<', dhtml)
            if m_art:
                cand["author"] = f"{html.unescape(m_art.group(1)).strip()} (Openclipart)"
        except Exception:
            pass

    # Cached remote download
    h = hashlib.sha256(url.encode()).hexdigest()[:24]
    cached = list(DOWNLOAD_CACHE_DIR.glob(f"{h}.*"))
    if cached:
        raw = cached[0].read_bytes()
        is_svg = cached[0].suffix == ".svg" or raw.lstrip()[:20].lower().startswith((b"<svg", b"<?xml"))
        return raw, is_svg

    raw = http_get(url, timeout=15)
    is_svg = cand.get("is_vector", False) or raw.lstrip()[:40].lower().startswith((b"<svg", b"<?xml"))
    ext = ".svg" if is_svg else ".bin"
    (DOWNLOAD_CACHE_DIR / f"{h}{ext}").write_bytes(raw)
    return raw, is_svg


def cmd_stage(args: argparse.Namespace) -> None:
    ensure_dirs()
    groups = load_json(GROUPS_PATH, {})
    ill = load_illustrations()
    state = load_state()
    base = baseline_words()
    ico_index = load_iconify_index()

    picks: dict[str, int] = {}
    for p in args.pick or []:
        w, idx = p.split("=", 1)
        picks[w.strip()] = int(idx.strip())

    target_words: list[str] = []
    if args.words:
        target_words = [w.strip() for w in args.words.split(",") if w.strip()]
    elif picks:
        target_words = list(picks.keys())
    elif args.group:
        target_words = [w for w, meta in sorted(groups.items()) if meta["group"] == args.group]
    else:
        raise SystemExit("Specify --group, --words, or --pick")

    sha_map, dh_map = existing_art_hashes()
    staged_sha: dict[str, str] = {}

    for w in target_words:
        if w in base or w in ill["entries"] or w in ill["excluded"]:
            continue
        wstate = state["words"].get(w)
        if not wstate or not wstate.get("candidates"):
            continue
        if wstate.get("status") == "staged" and w not in picks and not args.restage:
            continue

        cands = wstate["candidates"]
        idx = picks.get(w, wstate.get("current_idx", 0))
        staged_ok = False
        while idx < len(cands):
            cand = cands[idx]
            out_path = STAGED_DIR / f"{w}.png"
            try:
                raw, is_svg = fetch_candidate_bytes(cand, ico_index)
                width, height, nbytes = rasterize_and_optimize(raw, is_svg, bool(cand.get("is_photo")), out_path)
                png_bytes = out_path.read_bytes()
                if not png_bytes.startswith(b"\x89PNG\r\n\x1a\n") or nbytes > MAX_BYTES or width > MAX_DIM or height > MAX_DIM:
                    raise ValueError(f"Invalid output {width}x{height} {nbytes}B")
                sha = hashlib.sha256(png_bytes).hexdigest()
                if sha in sha_map or sha in staged_sha:
                    dup_of = sha_map.get(sha) or staged_sha.get(sha)
                    wstate.setdefault("rejected", []).append({"url": cand["url"], "reason": f"exact_sha256_duplicate_of_{dup_of}"})
                    idx += 1
                    continue
                with Image.open(out_path) as im:
                    # Quick blankness check
                    extrema = im.convert("L").getextrema()
                    if extrema[1] - extrema[0] < 12:
                        raise ValueError("Blank/uniform image")
                    dh = compute_dhash(im)
                near = [lbl for h2, lbl in dh_map.items() if hamming(dh, h2) <= 5]
                staged_sha[sha] = w
                wstate["status"] = "staged"
                wstate["current_idx"] = idx
                wstate["staged_file"] = str(out_path)
                wstate["staged_meta"] = {
                    "width": width,
                    "height": height,
                    "bytes": nbytes,
                    "sha256": sha,
                    "dhash": dh,
                    "dhash_warnings": near[:3],
                }
                warn = f" [SIMILAR: {near[0]}]" if near else ""
                print(f"  staged {w:16s} <- {cand['source']}:{cand['title'][:28]} ({width}x{height}, {nbytes/1024:.1f}KB){warn}")
                staged_ok = True
                break
            except Exception as e:
                print(f"  [stage skip] {w} cand#{idx} ({cand.get('source')}): {e}")
                wstate.setdefault("rejected", []).append({"url": cand["url"], "reason": f"render_error:{e}"})
                idx += 1
        if not staged_ok:
            wstate["status"] = "pending"
            wstate["current_idx"] = idx

    save_json_atomic(STATE_PATH, state)


def cmd_stage_url(args: argparse.Namespace) -> None:
    """Directly stage a manually chosen open-licensed image URL for a word."""
    ensure_dirs()
    ill = load_illustrations()
    state = load_state()
    base = baseline_words()
    w = args.word.strip()
    if w in base or w in ill["entries"]:
        raise SystemExit(f"{w} already has approved art")
    lic = normalize_license(args.license)
    if not lic:
        raise SystemExit(f"Disallowed license: {args.license}")

    cand = {
        "source": args.source,
        "id": args.id or w,
        "title": args.title or w,
        "author": args.author,
        "license": lic,
        "url": args.url,
        "page_url": args.page_url or args.url,
        "is_photo": args.photo,
        "is_vector": args.url.lower().endswith(".svg"),
        "score": 100,
    }
    wstate = state["words"].setdefault(w, {"status": "pending", "rejected": [], "candidates": []})
    wstate["candidates"].insert(0, cand)
    wstate["current_idx"] = 0
    wstate["status"] = "pending"
    save_json_atomic(STATE_PATH, state)

    ns = argparse.Namespace(words=w, group=None, pick=[f"{w}=0"], restage=True)
    cmd_stage(ns)


def cmd_sheet(args: argparse.Namespace) -> None:
    ensure_dirs()
    groups = load_json(GROUPS_PATH, {})
    young = young_vocab()
    state = load_state()

    words: list[str] = []
    if args.words:
        words = [
            w.strip() for w in args.words.split(",")
            if w.strip() and state["words"].get(w.strip(), {}).get("status") == "staged"
        ]
    elif args.group:
        words = [
            w for w, meta in sorted(groups.items())
            if meta["group"] == args.group and state["words"].get(w, {}).get("status") == "staged"
        ]
    else:
        words = sorted(w for w, ws in state["words"].items() if ws.get("status") == "staged")

    if not words:
        print("No staged words to render sheet.")
        return

    per_sheet = args.per_sheet
    cols = 5
    tile_w, tile_h = 264, 308
    ttf_path = Path("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf")
    if ttf_path.exists():
        font_bold = ImageFont.truetype(str(ttf_path), 13)
        font = ImageFont.truetype(str(ttf_path), 11)
    else:
        font_bold = font = ImageFont.load_default()
    prefix = args.out_prefix or args.group or "custom"

    # Remove old sheets with same prefix
    for old in SHEETS_DIR.glob(f"{prefix}_*.png"):
        old.unlink()

    sheets: list[Path] = []
    for chunk_idx in range(0, len(words), per_sheet):
        chunk = words[chunk_idx:chunk_idx + per_sheet]
        rows_cnt = (len(chunk) + cols - 1) // cols
        sheet = Image.new("RGB", (cols * tile_w, rows_cnt * tile_h), (235, 240, 246))
        draw = ImageDraw.Draw(sheet)

        for i, w in enumerate(chunk):
            c, r = i % cols, i // cols
            x0, y0 = c * tile_w, r * tile_h
            wstate = state["words"][w]
            cand = wstate["candidates"][wstate["current_idx"]]
            smeta = wstate["staged_meta"]
            meaning = young.get(w, {}).get("meaning", "")
            lvl = young.get(w, {}).get("level", "?")[0].upper()

            # Dark Android preview box
            draw.rectangle([x0 + 6, y0 + 6, x0 + tile_w - 6, y0 + tile_h - 6], fill=(248, 250, 252), outline=(180, 195, 210), width=1)
            draw.rectangle([x0 + 12, y0 + 40, x0 + tile_w - 12, y0 + 252], fill=ANDROID_BG)

            staged_p = Path(wstate["staged_file"])
            if staged_p.exists():
                with Image.open(staged_p) as im:
                    im_copy = im.convert("RGB")
                    im_copy.thumbnail((224, 198), Image.Resampling.LANCZOS)
                    px = x0 + (tile_w - im_copy.width) // 2
                    py = y0 + 40 + (212 - im_copy.height) // 2
                    sheet.paste(im_copy, (px, py))

            # Labels
            draw.text((x0 + 12, y0 + 8), f"{w} ({lvl})", fill=(15, 23, 42), font=font_bold)
            draw.text((x0 + 12, y0 + 23), meaning[:32], fill=(37, 99, 235), font=font)
            src_line = f"{cand['source'][:18]} | {cand['license']}"
            stat_line = f"{smeta['width']}x{smeta['height']} | {smeta['bytes']/1024:.1f}KB | c{wstate['current_idx']+1}/{len(wstate['candidates'])}"
            draw.text((x0 + 12, y0 + 258), src_line[:36], fill=(51, 65, 85), font=font)
            draw.text((x0 + 12, y0 + 274), stat_line, fill=(100, 116, 139), font=font)
            if smeta.get("dhash_warnings"):
                draw.text((x0 + 12, y0 + 290), f"SIM: {smeta['dhash_warnings'][0][:28]}", fill=(185, 28, 28), font=font)

        out_sheet = SHEETS_DIR / f"{prefix}_{chunk_idx // per_sheet + 1:02d}.png"
        sheet.save(out_sheet, format="PNG")
        sheets.append(out_sheet)
        print(f"Sheet saved: {out_sheet} ({len(chunk)} tiles)")


def cmd_approve(args: argparse.Namespace) -> None:
    ensure_dirs()
    groups = load_json(GROUPS_PATH, {})
    ill = load_illustrations()
    state = load_state()
    base = baseline_words()

    except_words = {w.strip() for w in (args.except_words or "").split(",") if w.strip()}
    words: list[str] = []
    if args.words:
        words = [w.strip() for w in args.words.split(",") if w.strip()]
    elif args.all_staged:
        for w, ws in sorted(state["words"].items()):
            if ws.get("status") != "staged":
                continue
            if args.group and groups.get(w, {}).get("group") != args.group:
                continue
            if w not in except_words:
                words.append(w)
    else:
        raise SystemExit("Specify --words or --all-staged")

    sha_map, _ = existing_art_hashes()
    approved_cnt = 0

    for w in words:
        if w in base:
            raise SystemExit(f"Refusing to touch baseline word {w}")
        if w in ill["entries"]:
            print(f"  [skip] {w} already approved")
            continue
        ws = state["words"].get(w)
        if not ws or ws.get("status") != "staged":
            raise SystemExit(f"Word {w} is not staged")
        cand = ws["candidates"][ws["current_idx"]]
        lic = normalize_license(cand["license"])
        if not lic:
            raise SystemExit(f"Invalid license for {w}: {cand['license']}")
        if is_forbidden_text(cand.get("title", ""), cand.get("author", ""), cand.get("url", "")):
            raise SystemExit(f"Forbidden marker detected in {w}: {cand}")
        staged_p = Path(ws["staged_file"])
        raw = staged_p.read_bytes()
        sha = hashlib.sha256(raw).hexdigest()
        if sha in sha_map:
            raise SystemExit(f"Duplicate SHA256 for {w}: matches {sha_map[sha]}")

        code = ill["next_code"]
        while (ART_DIR / f"{code:03d}.png").exists():
            code += 1
        dest_rel = f"art/{code:03d}.png"
        dest_path = ROOT / dest_rel
        shutil.copy2(staged_p, dest_path)
        ill["next_code"] = code + 1
        sha_map[sha] = f"{w} ({dest_rel})"

        gmeta = groups[w]
        smeta = ws["staged_meta"]
        ill["entries"][w] = {
            "image": dest_rel,
            "part_of_speech": gmeta["part_of_speech"],
            "grammar_pos": gmeta.get("grammar_pos", gmeta["part_of_speech"]),
            "group": gmeta["group"],
            "source": cand["source"],
            "author": cand["author"],
            "license": lic,
            "source_url": cand["page_url"],
            "sha256": sha,
            "dhash": smeta["dhash"],
            "width": smeta["width"],
            "height": smeta["height"],
            "bytes": smeta["bytes"],
            "reviewed": True,
        }
        ws["status"] = "approved"
        approved_cnt += 1
        print(f"  approved {w:16s} -> {dest_rel} ({cand['source']}, {lic})")

    save_json_atomic(ILLUSTRATIONS_PATH, ill)
    save_json_atomic(STATE_PATH, state)
    print(f"Total approved in this call: {approved_cnt}")


def cmd_reject(args: argparse.Namespace) -> None:
    state = load_state()
    words = [w.strip() for w in args.words.split(",") if w.strip()]
    to_restage: list[str] = []
    for w in words:
        ws = state["words"].get(w)
        if not ws:
            continue
        cands = ws.get("candidates", [])
        idx = ws.get("current_idx", 0)
        if idx < len(cands):
            ws.setdefault("rejected", []).append({"url": cands[idx]["url"], "reason": args.reason})
            ws["current_idx"] = idx + 1
        ws["status"] = "pending"
        staged_p = STAGED_DIR / f"{w}.png"
        if staged_p.exists():
            staged_p.unlink()
        print(f"  rejected {w}: {args.reason} (next idx={ws['current_idx']}/{len(cands)})")
        if args.auto_next and ws["current_idx"] < len(cands):
            to_restage.append(w)
    save_json_atomic(STATE_PATH, state)
    if to_restage:
        cmd_stage(argparse.Namespace(words=",".join(to_restage), group=None, pick=None, restage=True))


def cmd_exclude(args: argparse.Namespace) -> None:
    groups = load_json(GROUPS_PATH, {})
    ill = load_illustrations()
    state = load_state()
    base = baseline_words()

    words = [w.strip() for w in args.words.split(",") if w.strip()]
    for w in words:
        if w in base or w in ill["entries"]:
            raise SystemExit(f"Cannot exclude already-illustrated word: {w}")
        g = groups.get(w, {}).get("group", "10_verbs_adj_other")
        rec: dict[str, Any] = {"group": g, "reason": args.reason, "note": args.note}
        if args.canonical:
            rec["canonical"] = args.canonical
        ill["excluded"][w] = rec
        ws = state["words"].setdefault(w, {"rejected": []})
        ws["status"] = "excluded"
        staged_p = STAGED_DIR / f"{w}.png"
        if staged_p.exists():
            staged_p.unlink()
        print(f"  excluded {w:16s} ({args.reason})")
    save_json_atomic(ILLUSTRATIONS_PATH, ill)
    save_json_atomic(STATE_PATH, state)


def cmd_exclude_hinted(args: argparse.Namespace) -> None:
    groups = load_json(GROUPS_PATH, {})
    ill = load_illustrations()
    state = load_state()
    base = baseline_words()
    cnt = 0
    for w, meta in sorted(groups.items()):
        if args.group and meta["group"] != args.group:
            continue
        hint = meta.get("exclude_hint")
        if not hint or w in base or w in ill["entries"]:
            continue
        ill["excluded"][w] = {
            "group": meta["group"],
            "reason": hint["reason"],
            "note": hint["note"],
            **({"canonical": hint["canonical"]} if hint.get("canonical") else {}),
        }
        state["words"].setdefault(w, {"rejected": []})["status"] = "excluded"
        cnt += 1
    save_json_atomic(ILLUSTRATIONS_PATH, ill)
    save_json_atomic(STATE_PATH, state)
    print(f"Excluded {cnt} pre-classified words.")


def cmd_sync(_args: argparse.Namespace) -> None:
    from content_review import apply_review, intended_image, load_review

    ill = load_illustrations()
    review = load_review()
    base = baseline_words()
    rows = load_json(CAMBRIDGE_PATH, [])

    # Safety: never modify baseline mappings
    by_word = {r["word"]: r for r in rows}
    for w, img in base.items():
        if w in by_word and by_word[w].get("image") not in (img, intended_image(w, img, review)):
            raise SystemExit(f"Baseline drift detected on {w}: {by_word[w].get('image')} vs {img}")

    for row in rows:
        w = row["word"]
        if w in ill["entries"] and ill["entries"][w].get("reviewed"):
            if w in base:
                raise SystemExit(f"Collision between illustrations.json and baseline for {w}")
            meta = ill["entries"][w]
            row["image"] = meta["image"]
            row["part_of_speech"] = meta["part_of_speech"]
        elif w not in base and row.get("level") != "b1":
            row.pop("image", None)
            row.pop("part_of_speech", None)

    rows = apply_review(rows)
    out_text = "[\n" + ",\n".join(json.dumps(r, ensure_ascii=False) for r in rows) + "\n]\n"
    CAMBRIDGE_PATH.write_text(out_text, encoding="utf8")
    print(f"Synced {CAMBRIDGE_PATH} ({len(out_text.encode('utf8'))} bytes)")

    # Write ATTRIBUTIONS.md
    cat_attrs = ill.get("catalog_attributions", {})
    all_attrs = list(cat_attrs.items()) + list(ill["entries"].items())
    by_src: dict[str, int] = {}
    for _, meta in all_attrs:
        by_src[meta["source"]] = by_src.get(meta["source"], 0) + 1

    lines = [
        "# Nguồn hình ảnh & Giấy phép — Timer Lock Learning",
        "",
        "Tài liệu này ghi nhận đầy đủ nguồn, tác giả và giấy phép cho toàn bộ hình minh họa từ nguồn mở trong `learning/art/` (`art/001.png`–`art/030.png` nâng cấp từ danh mục gốc và `art/201.png`–`art/824.png` bổ sung; nhóm `art/101.png`–`art/135.png` dùng từ `LICENSE-Fluent.txt`).",
        "",
        "## Quy định kiểm duyệt nguồn",
        "- **Từ chối ARASAAC**: Toàn bộ kho ARASAAC sử dụng giấy phép **CC BY-NC-SA 4.0** (cấm sử dụng thương mại). Để giữ kho từ vựng sạch về bản quyền, dự án không sử dụng hình từ ARASAAC.",
        "- **Không dùng**: Emoji, ảnh có watermark hoặc có điều khoản `NC` / `ND`. Ảnh tự tạo/AI theo yêu cầu ngày 20/12/2026 được phép khi kiểm duyệt đúng nghĩa, không logo/chữ gợi đáp án và có nguồn gốc ghi riêng trong [content-review.json](content-review.json). Bảng dưới giữ nguồn lịch sử của ảnh cũ; mã mới dùng ảnh độc lập, không ghi đè mã đang lưu đệm.",
        "- **Giấy phép được phép**: `MIT`, `CC0 1.0`, `Public Domain`, `CC BY`, `CC BY-SA`.",
        "",
        "## Thống kê theo nguồn",
        "",
        "| Nguồn | Giấy phép | Số ảnh | Liên kết |",
        "| --- | --- | ---: | --- |",
    ]
    for src, cnt in sorted(by_src.items(), key=lambda x: (-x[1], x[0])):
        smeta = SOURCE_CATALOG.get(src, {})
        lines.append(f"| `{src}` | {smeta.get('license', '')} | {cnt} | {smeta.get('url', '')} |")

    lines.extend([
        "",
        "## Danh sách chi tiết từng hình",
        "",
        "| Mã ảnh | Từ | Chủ đề | Nguồn | Tác giả | Giấy phép | URL nguồn |",
        "| --- | --- | --- | --- | --- | --- | --- |",
    ])
    for w, meta in sorted(all_attrs, key=lambda kv: kv[1]["image"]):
        author = meta["author"].replace("|", "/")
        lines.append(
            f"| `{meta['image']}` | `{w}` | `{meta['group']}` | `{meta['source']}` | {author} | {meta['license']} | {meta['source_url']} |"
        )
    ATTRIBUTIONS_PATH.write_text("\n".join(lines) + "\n", encoding="utf8")
    print(f"Updated {ATTRIBUTIONS_PATH} ({len(all_attrs)} entries: {len(cat_attrs)} catalog + {len(ill['entries'])} added)")


def cmd_status(_args: argparse.Namespace) -> None:
    groups = load_json(GROUPS_PATH, {})
    ill = load_illustrations()
    state = load_state()
    young = young_vocab()
    base = baseline_words()

    base_young = sum(1 for w in young if w in base)
    print(f"Young total: {len(young)} | baseline: {base_young} | approved_new: {len(ill['entries'])} | excluded: {len(ill['excluded'])} | remaining: {len(young) - base_young - len(ill['entries']) - len(ill['excluded'])}")
    print("-" * 86)
    for g in GROUP_ORDER:
        g_words = [w for w, m in groups.items() if m["group"] == g]
        app = sum(1 for w in g_words if w in ill["entries"])
        exc = sum(1 for w in g_words if w in ill["excluded"])
        stg = sum(1 for w in g_words if state["words"].get(w, {}).get("status") == "staged" and w not in ill["entries"] and w not in ill["excluded"])
        pend = len(g_words) - app - exc - stg
        print(f"{g:22s} ({GROUP_TITLES[g]:34s}) total={len(g_words):3d} app={app:3d} stg={stg:3d} pend={pend:3d} exc={exc:3d}")


def cmd_missing(args: argparse.Namespace) -> None:
    groups = load_json(GROUPS_PATH, {})
    ill = load_illustrations()
    state = load_state()
    young = young_vocab()
    base = baseline_words()

    for g in ([args.group] if args.group else GROUP_ORDER):
        words = [w for w, m in sorted(groups.items()) if m["group"] == g and w not in base and w not in ill["entries"] and w not in ill["excluded"]]
        if not words:
            continue
        print(f"\n=== {g} ({len(words)} remaining) ===")
        for w in words:
            ws = state["words"].get(w, {})
            st = ws.get("status", "pending")
            nc = len(ws.get("candidates", []))
            print(f"  {w:18s} [{st:7s} c={nc:2d}] {young[w]['meaning']}")


def cmd_audit(_args: argparse.Namespace) -> None:
    sys.path.insert(0, str(REPO_ROOT / "server"))
    from devices import Learning
    from content_review import apply_review, intended_image, load_review

    groups = load_json(GROUPS_PATH, {})
    ill = load_illustrations()
    young = young_vocab()
    base = baseline_words()
    rows = load_json(CAMBRIDGE_PATH, [])

    errors: list[str] = []
    review = load_review()
    if apply_review(json.loads(CAMBRIDGE_PATH.read_text(encoding="utf-8"))) != rows:
        errors.append("Catalog review overrides are not applied")
    # 1. Check cambridge.json size & Learning.parse
    raw = CAMBRIDGE_PATH.read_bytes()
    if len(raw) > 524_288:
        errors.append(f"cambridge.json too large: {len(raw)} > 524288")
    try:
        parsed = Learning.parse(raw)
    except Exception as e:
        errors.append(f"Learning.parse failed: {e}")
        parsed = {}

    # 2. Check baseline immutability
    row_words = {r["word"] for r in rows}
    base_images = set(base.values())
    for w, img in base.items():
        if w in row_words and parsed.get(w) != (intended_image(w, img, review) or ""):
            errors.append(f"Baseline mismatch for {w}: expected {img}, got {parsed.get(w)}")
        p = ROOT / img
        if not p.exists():
            errors.append(f"Missing baseline file {p}")
    for w, meta in ill["entries"].items():
        if meta.get("image") in base_images:
            errors.append(f"Entry {w} reuses baseline image path {meta.get('image')}")

    # Check unused baseline art/025.png still exists
    if not (ART_DIR / "025.png").exists():
        errors.append("Missing baseline art/025.png")

    # 3. Check accounting across 1190 young words
    base_young = {w for w in young if w in base}
    entries_set = set(ill["entries"].keys())
    excluded_set = set(ill["excluded"].keys())
    if base_young & entries_set or entries_set & excluded_set or base_young & excluded_set:
        errors.append("Overlap among baseline, entries, and excluded")
    missing_acct = set(young.keys()) - (base_young | entries_set | excluded_set)
    if missing_acct:
        errors.append(f"{len(missing_acct)} young words unaccounted for: {sorted(missing_acct)[:10]}")

    # 4. Check all art/*.png files, cambridge.json images, and illustrations.json metadata
    sha_seen: dict[str, str] = {}
    file_hashes: dict[str, str] = {}
    dh_list: list[tuple[str, str]] = []
    total_bytes = 0
    for p in sorted(ART_DIR.glob("*.png")):
        b = p.read_bytes()
        total_bytes += len(b)
        if not b.startswith(b"\x89PNG\r\n\x1a\n"):
            errors.append(f"Bad PNG signature art/{p.name}")
        code = int(p.stem)
        limit = MAX_BYTES if (code <= 30 or code >= 201) else 65_536
        if not (1 <= len(b) <= limit):
            errors.append(f"Size out of range art/{p.name}: {len(b)} bytes (limit {limit})")
        sha = hashlib.sha256(b).hexdigest()
        if sha in sha_seen:
            errors.append(f"Duplicate SHA256: art/{p.name} == {sha_seen[sha]}")
        sha_seen[sha] = f"art/{p.name}"
        file_hashes[f"art/{p.name}"] = sha
        with Image.open(p) as im:
            if not (1 <= im.width <= MAX_DIM and 1 <= im.height <= MAX_DIM):
                errors.append(f"Dimension out of range art/{p.name}: {im.size}")

    for row in rows:
        img = row.get("image")
        if not img:
            continue
        w = row["word"]
        if not re.fullmatch(r"art/[0-9]{3,5}\.png", img):
            errors.append(f"Bad path format {w}: {img}")
            continue
        p = ROOT / img
        if not p.exists():
            errors.append(f"Missing PNG {w}: {img}")
            continue
        with Image.open(p) as im:
            dh_list.append((w, compute_dhash(im)))

    cat_items = {item["word"]: item for item in load_json(CATALOG_PATH, [])}
    cat_attrs = ill.get("catalog_attributions", {})
    if set(cat_attrs.keys()) != set(cat_items.keys()):
        errors.append(f"catalog_attributions key mismatch: {len(cat_attrs)} vs {len(cat_items)}")

    for label, mapping in (("catalog", cat_attrs), ("entries", ill["entries"])):
        for w, meta in mapping.items():
            if not meta.get("reviewed"):
                errors.append(f"Unreviewed {label} entry: {w}")
            if not all(meta.get(k) for k in ("image", "part_of_speech", "source", "author", "license", "source_url")):
                errors.append(f"Incomplete {label} metadata: {w}")
            if not normalize_license(meta.get("license", "")):
                errors.append(f"Disallowed license for {label}:{w}: {meta.get('license')}")
            if is_forbidden_text(meta.get("source", ""), meta.get("author", ""), meta.get("source_url", "")):
                errors.append(f"Forbidden marker in {label}:{w}")
            if label == "entries" and parsed.get(w) != (intended_image(w, meta.get("image"), review) or ""):
                errors.append(f"Out of sync with cambridge.json: {w}")
            if label == "catalog":
                if w in cat_items and meta.get("image") != cat_items[w]["image"]:
                    errors.append(f"Catalog image mismatch for {w}: {meta.get('image')} vs {cat_items[w]['image']}")
                if meta.get("sha256") != file_hashes.get(meta.get("image", "")):
                    errors.append(f"Catalog SHA256 mismatch for {w} ({meta.get('image')})")

    for w, decision in review["art"].items():
        if decision.get("image") and (parsed.get(w) != decision["image"]
                or file_hashes.get(decision["image"]) != decision.get("sha256")
                or decision.get("source") != "project-original-imagegen"
                or not decision.get("review_note")):
            errors.append(f"Invalid replacement or missing provenance for {w}")
        if decision.get("previous") not in file_hashes:
            errors.append(f"Missing preserved legacy art for {w}")

    near_dups = []
    for i in range(len(dh_list)):
        for j in range(i + 1, len(dh_list)):
            if hamming(dh_list[i][1], dh_list[j][1]) <= 4:
                near_dups.append((dh_list[i][0], dh_list[j][0]))

    by_src: dict[str, int] = {}
    for meta in list(cat_attrs.values()) + list(ill["entries"].values()):
        by_src[meta["source"]] = by_src.get(meta["source"], 0) + 1

    print(f"cambridge.json size: {len(raw):,} B / 524,288 B")
    print(f"Total PNG files in art/: {len(list(ART_DIR.glob('*.png')))} | Total size: {total_bytes:,} B ({total_bytes / (1024*1024):.2f} MB)")
    print(f"Young baseline: {len(base_young)} | Added: {len(entries_set)} | Legacy illustrated mappings: {len(base_young) + len(entries_set)} | Excluded: {len(excluded_set)}")
    print("Sources breakdown (001-030 + 201-824):", json.dumps(by_src, indent=2))
    print(f"Active illustrations after content review: {len(dh_list)}")
    print(f"Near perceptual duplicates (hamming <= 4): {len(near_dups)} {near_dups[:15]}")
    if errors:
        print(f"AUDIT FAILED with {len(errors)} errors:")
        for err in errors[:30]:
            print("  -", err)
        sys.exit(1)
    print("AUDIT PASSED (0 errors)")


def build_parser() -> argparse.ArgumentParser:
    p = argparse.ArgumentParser(description="Timer Lock Learning illustration curation tool")
    sub = p.add_subparsers(dest="cmd", required=True)

    sub.add_parser("init-caches")
    sub.add_parser("status")

    pm = sub.add_parser("missing")
    pm.add_argument("--group")

    ps = sub.add_parser("search")
    ps.add_argument("--group")
    ps.add_argument("--words")
    ps.add_argument("--query", action="append")
    ps.add_argument("--sources")
    ps.add_argument("--online", action="store_true")
    ps.add_argument("--refresh", action="store_true")
    ps.add_argument("--include-hinted", action="store_true")

    pst = sub.add_parser("stage")
    pst.add_argument("--group")
    pst.add_argument("--words")
    pst.add_argument("--pick", action="append")
    pst.add_argument("--restage", action="store_true")

    psu = sub.add_parser("stage-url")
    psu.add_argument("--word", required=True)
    psu.add_argument("--url", required=True)
    psu.add_argument("--source", required=True)
    psu.add_argument("--author", required=True)
    psu.add_argument("--license", required=True)
    psu.add_argument("--page-url", default="")
    psu.add_argument("--title", default="")
    psu.add_argument("--id", default="")
    psu.add_argument("--photo", action="store_true")

    psh = sub.add_parser("sheet")
    psh.add_argument("--group")
    psh.add_argument("--words")
    psh.add_argument("--per-sheet", type=int, default=30)
    psh.add_argument("--out-prefix")

    pa = sub.add_parser("approve")
    pa.add_argument("--group")
    pa.add_argument("--words")
    pa.add_argument("--all-staged", action="store_true")
    pa.add_argument("--except-words")

    pr = sub.add_parser("reject")
    pr.add_argument("--words", required=True)
    pr.add_argument("--reason", required=True)
    pr.add_argument("--auto-next", action="store_true")

    pe = sub.add_parser("exclude")
    pe.add_argument("--words", required=True)
    pe.add_argument("--reason", required=True)
    pe.add_argument("--note", required=True)
    pe.add_argument("--canonical", default="")

    peh = sub.add_parser("exclude-hinted")
    peh.add_argument("--group")

    sub.add_parser("sync")
    sub.add_parser("audit")
    return p


def main() -> None:
    args = build_parser().parse_args()
    dispatch = {
        "init-caches": cmd_init_caches,
        "status": cmd_status,
        "missing": cmd_missing,
        "search": cmd_search,
        "stage": cmd_stage,
        "stage-url": cmd_stage_url,
        "sheet": cmd_sheet,
        "approve": cmd_approve,
        "reject": cmd_reject,
        "exclude": cmd_exclude,
        "exclude-hinted": cmd_exclude_hinted,
        "sync": cmd_sync,
        "audit": cmd_audit,
    }
    dispatch[args.cmd](args)


if __name__ == "__main__":
    main()
