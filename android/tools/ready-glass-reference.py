#!/usr/bin/env python3
"""Recreate the light Ready Start skin from the pinned, approved PNG (Pillow + NumPy)."""
import argparse
from pathlib import Path

import numpy as np
from PIL import Image, ImageFilter

ROOT = Path(__file__).resolve().parents[2]
SOURCE = ROOT / "docs/ui-baseline/RTL-android-glass-buttons.png"
RESOURCE = ROOT / "android/app/src/main/res/drawable-xxhdpi/rtl_ready_start.9.png"
# Source coordinates, including shadow but not the adjacent purple / gray controls.
CROP = (60, 684, 804, 828)


def generate():
    with Image.open(SOURCE) as source:
        if source.size != (1536, 1024):
            raise ValueError("The approved Glass reference has changed dimensions")
        rgb = np.array(source.convert("RGB"), dtype=np.float32)
    x0, y0, x1, y1 = CROP
    original = rgb[y0:y1, x0:x1].copy()
    ink = np.zeros(original.shape[:2], dtype=bool)
    # Only remove the dark green label and play icon. The foil reflection
    # and glass body are sampled from the artwork, not painted anew.
    mid = original[26:89, 241:524]
    ink[26:89, 241:524] = (mid[:, :, 0] < 151) & (mid[:, :, 1] < 205)
    ink = np.asarray(Image.fromarray(ink).convert("L").filter(ImageFilter.MaxFilter(7))) > 0

    face = original.copy()
    # Inpaint the masked glyphs from the neighboring texture using a harmonic
    # fill. Leave every unmasked pixel untouched, including the colored rims.
    for row, columns in enumerate(ink):
        selected = np.flatnonzero(columns)
        if selected.size:
            good = np.flatnonzero(~columns)
            for c in range(3):
                face[row, selected, c] = np.interp(selected, good, original[row, good, c])
    for _ in range(110):
        averaged = (face[:-2, 1:-1] + face[2:, 1:-1] +
                    face[1:-1, :-2] + face[1:-1, 2:]) * 0.25
        face[1:-1, 1:-1][ink[1:-1, 1:-1]] = averaged[ink[1:-1, 1:-1]]

    height, width = ink.shape
    y, x = np.mgrid[:height, :width]
    # Estimate the white card behind the flattened image from its two margins.
    left = np.median(rgb[y0:y1, 43:55], axis=1)
    right = np.median(rgb[y0:y1, 809:821], axis=1)
    mix = (x[:, :, None] + x0 - 49) / (815 - 49)
    background = np.clip((1 - mix) * left[:, None] + mix * right[:, None], 0, 255)
    difference = face - background
    # Recover the source texture first; unmatte the shadow outside the capsule so
    # the original light-blue card doesn't appear as a rectangle over the UI.
    corner_x = np.maximum(np.abs(x + x0 - 431.5) - 303.5, 0)
    corner_y = np.maximum(np.abs(y + y0 - 746) - 13, 0)
    capsule = np.sqrt(corner_x**2 + corner_y**2)
    body = np.clip((49 - capsule) / 17, 0, 1)
    shadow = np.clip((np.max(np.abs(difference), axis=2) - 2) / 125, 0, 0.82)
    vanishing_edge = np.clip(np.minimum.reduce([x, width - 1 - x, y, height - 1 - y]) / 5, 0, 1)
    alpha_min = np.max(np.where(difference < 0, -difference / np.maximum(background, 1),
                                 difference / np.maximum(255 - background, 1)), axis=2)
    alpha = np.clip(np.maximum.reduce([body * .94, shadow, alpha_min]) * vanishing_edge, 0, 1)
    fg = np.clip(background + difference / np.maximum(alpha[:, :, None], .001), 0, 255)
    # Lower the optical density of the face only. Leave highlights, rim,
    # green lower bevel and shadow anchored to the approved artwork.
    # Do not unmatte again after lowering alpha: that would cancel the change.
    def smoothstep(edge0, edge1, values):
        t = np.clip((values - edge0) / (edge1 - edge0), 0, 1)
        return t * t * (3 - 2 * t)

    horizontal = smoothstep(27, 94, np.minimum(x, width - 1 - x))
    vertical = smoothstep(14, 37, y) * (1 - smoothstep(92, 109, y))
    clear_face = horizontal * vertical
    alpha *= 1 - 0.54 * clear_face
    pixels = np.rint(np.dstack([fg, alpha * 255])).astype(np.uint8)
    out = Image.new("RGBA", (width + 2, height + 2))
    out.paste(Image.fromarray(pixels), (1, 1))
    # Narrow horizontal band near the center. The button is held at 48dp by
    # the drawable layer; the few vertical marks are needed by aapt2.
    for col in range(355, 390):
        out.putpixel((col + 1, 0), (0, 0, 0, 255))
    for row in range(61, 71):
        out.putpixel((0, row + 1), (0, 0, 0, 255))
    return out, original, background, ink


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--check", action="store_true")
    args = parser.parse_args()
    out, *_ = generate()
    if args.check:
        with Image.open(RESOURCE) as saved:
            if saved.size != out.size or saved.tobytes() != out.tobytes():
                raise SystemExit("The packaged Start skin differs from the reference extraction")
    else:
        out.save(RESOURCE, optimize=True)
