"""Check shared palette values and the foreground/background pairs used by the UI."""
import re
import unittest
from pathlib import Path


def luminance(color):
    values = [int(color[i:i+2], 16)/255 for i in (1, 3, 5)]
    return sum(k * (v/12.92 if v <= .04045 else ((v+.055)/1.055)**2.4)
               for k, v in zip((.2126, .7152, .0722), values))


class Palette(unittest.TestCase):
    def test_shared_contrast(self):
        root = Path(__file__).parents[1]
        android = next((root/"android/app/src/main").rglob("TimerUi.kt")).read_text()
        windows = (root/"windows/SessionForm.cs").read_text()
        css = (root/"server/web/style.css").read_text().split("/* Unified UI")[1]
        rows = [re.findall("#[0-9A-F]{6}", line) for line in android.splitlines() if line.count("#") == 11]
        self.assertEqual(len(rows), 6)
        for index, colors in enumerate(rows):
            self.assertIn(" ".join(colors), windows)
            web = re.findall("#[0-9A-F]{6}", css.splitlines()[1+index//2])
            self.assertEqual(web[index % 2::2], colors[:8])
            light = list(map(luminance, colors))
            checks = [(2, 7), (6, 5)] + [(i, j) for i in (2, 3, 4, 5, 8, 9, 10) for j in (0, 1)]
            for i, j in checks:
                a, b = sorted([light[i], light[j]])
                self.assertGreaterEqual((b+.05)/(a+.05), 3 if i == 4 else 4.5, (colors[i], colors[j]))
