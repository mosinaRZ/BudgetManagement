"""Source-level checks for UI rules that need no Android SDK."""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1] / "app" / "src" / "main"
UI = ROOT / "java" / "ir" / "hamedan" / "budgetmanagement" / "ui"


class TouchTargets(unittest.TestCase):
    def test_small_icon_buttons_keep_a_48dp_target(self):
        bad = []
        for path in UI.rglob("*.kt"):
            text = path.read_text("utf-8")
            for match in re.finditer(r"\bIconButton\(", text):
                head = text[match.end():match.end() + 300].split("{")[0]
                if re.search(r"Modifier\s*\.size\((?:[0-3]?\d)\.dp\)", head):
                    bad.append(f"{path.name}:{text.count(chr(10), 0, match.start()) + 1}")
        self.assertEqual([], bad)


class ViewModelsAreAndroidFree(unittest.TestCase):
    def test_view_models_do_not_depend_on_context(self):
        app = ROOT.parents[0]
        bad = [p.name for p in app.rglob("*ViewModel.kt")
               if "test" not in p.parts and re.search(r"^import android\.content\.Context$", p.read_text("utf-8"), re.M)]
        self.assertEqual([], sorted(bad))


class ThemeContrast(unittest.TestCase):
    """WCAG AA: 4.5:1 for text, on the pairs the app draws text with."""

    def test_text_pairs_are_readable_in_both_themes(self):
        source = (UI / "theme" / "Color.kt").read_text("utf-8")

        def luminance(value):
            c = [int(value[i:i + 2], 16) / 255 for i in (0, 2, 4)]
            c = [x / 12.92 if x <= 0.04045 else ((x + 0.055) / 1.055) ** 2.4 for x in c]
            return 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2]

        roles = ["primary", "secondary", "tertiary", "error", "primaryContainer", "secondaryContainer",
                 "tertiaryContainer", "errorContainer", "background", "surface", "surfaceVariant"]
        pairs = [("on" + r[0].upper() + r[1:], r) for r in roles]
        pairs += [(f, b) for f in ("primary", "tertiary", "error", "onSurfaceVariant")
                  for b in ("background", "surfaceContainerHighest")]
        bad = []
        for scheme in ("LightColorScheme", "DarkColorScheme"):
            block = source.split(f"val {scheme}")[1].split("\nval ")[0]
            colors = dict(re.findall(r"^\s*(\w+)\s*=\s*Color\(0xFF(\w{6})\)", block, re.M))
            for fg, bg in pairs:
                if fg in colors and bg in colors:
                    low, high = sorted([luminance(colors[fg]), luminance(colors[bg])])
                    ratio = (high + 0.05) / (low + 0.05)
                    if ratio < 4.5:
                        bad.append(f"{scheme}: {fg} on {bg} = {ratio:.2f}")
        self.assertEqual([], bad)


class Encoding(unittest.TestCase):
    def test_no_mis_decoded_emoji_literals(self):
        # UTF-8 emoji read as Windows-1252 start with these two characters (audit L-01).
        bad = [p.name for p in ROOT.parents[0].rglob("*.kt")
               if "test" not in p.parts and '"\u00f0\u0178' in p.read_text("utf-8")]
        self.assertEqual([], bad)


if __name__ == "__main__":
    unittest.main()
