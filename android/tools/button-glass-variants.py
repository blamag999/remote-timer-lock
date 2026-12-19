#!/usr/bin/env python3
"""Generate Android button skins from the approved translucent Start face."""
import argparse
from pathlib import Path

from PIL import Image
import numpy as np

ROOT = Path(__file__).resolve().parents[2]
DRAWABLE = ROOT / "android/app/src/main/res/drawable-xxhdpi"
START = DRAWABLE / "rtl_ready_start.9.png"
TARGET = {"neutral": (89, 113, 148), "learn": (130, 69, 223),
          "forward": (32, 108, 228)}
LUMA = np.array([.2126, .7152, .0722])


def skin(image, compact):
    if compact:
        # Keep both original rounded ends; replace only the long flat span.
        center = image.crop((105, 0, 639, 144)).resize((22, 144), Image.Resampling.LANCZOS)
        face = Image.new("RGBA", (144, 144))
        face.paste(image.crop((0, 0, 105, 144)).resize((61, 144), Image.Resampling.LANCZOS), (0, 0))
        face.paste(center, (61, 0))
        face.paste(image.crop((639, 0, 744, 144)).resize((61, 144), Image.Resampling.LANCZOS), (83, 0))
        image = face
        span = (59, 85)
    else:
        span = (96, 648)
    out = Image.new("RGBA", (image.width + 2, image.height + 2))
    out.paste(image, (1, 1))
    for x in range(*span):
        out.putpixel((x + 1, 0), (0, 0, 0, 255))
    for y in range(60, 71):
        out.putpixel((0, y + 1), (0, 0, 0, 255))
    return out


def assets():
    base = np.array(Image.open(START).convert("RGBA"), dtype=np.float64)[1:-1, 1:-1] / 255
    yield "rtl_glass_start_compact.9.png", skin(Image.fromarray(np.rint(base * 255).astype(np.uint8)), True)
    rgb = base[:, :, :3]
    luma = (rgb @ LUMA)[:, :, None]
    chroma = (rgb.max(axis=2) - rgb.min(axis=2))[:, :, None]
    for key, tint in TARGET.items():
        tint = np.array(tint) / 255
        # Recolor chroma, not the light/shadow profile or the alpha mask.
        dst = luma + (tint - tint @ LUMA) * chroma * (1.10 if key != "neutral" else .78)
        recolor = np.rint(np.dstack((np.clip(dst, 0, 1), base[:, :, 3])) * 255).astype(np.uint8)
        img = Image.fromarray(recolor)
        yield f"rtl_glass_{key}.9.png", skin(img, False)
        yield f"rtl_glass_{key}_compact.9.png", skin(img, True)


if __name__ == "__main__":
    p = argparse.ArgumentParser()
    p.add_argument("--check", action="store_true")
    args = p.parse_args()
    for name, expected in assets():
        path = DRAWABLE / name
        if args.check:
            with Image.open(path) as actual:
                if actual.size != expected.size or actual.tobytes() != expected.tobytes():
                    raise SystemExit(f"Glass asset mismatch: {name}")
        else:
            expected.save(path, optimize=True)
