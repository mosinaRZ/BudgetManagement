"""Checks the app's string resources without an Android SDK (H-07)."""
import re
import unittest
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1] / "app" / "src"
RES = ROOT / "main" / "res"
PERSIAN = re.compile("[\u0600-\u06FF]")
STRING_LITERAL = re.compile(r'"(?:[^"\\\n]|\\.)*"')
# Only translations count: codes such as "fa-IR" / "en-US" are not interface text.
PAIR = re.compile(r'if \((?:isPersian|isFa|persian)\)\s*"(?:[^"\\\n]|\\.)*[\u0621-\u06ff](?:[^"\\\n]|\\.)*"\s*else\s*"')

# Sources that still choose between two literals inline. Shrink this list; never add to it.
NOT_YET_MIGRATED = {
    "AdminFormat.kt",
    "AdminLabels.kt",
    "ApiHttpClient.kt",
    "AuthSupport.kt",
    "BiometricReminderSheet.kt",
    "ErrorMessages.kt",
    "FinancialIndicatorsSection.kt",
    
    "StringMapper.kt",
    "TransactionShareFormatter.kt",
}


def resources(directory):
    found = {}
    # The admin flavor adds its own strings, so they never ship in the public app.
    paths = [*(RES / directory).glob("*.xml"), *(ROOT / "admin" / "res" / directory).glob("*.xml")]
    for path in sorted(paths):
        for element in ET.parse(path).getroot():
            if element.tag in ("string", "plurals", "string-array"):
                key = (element.tag.replace("string-array", "array"), element.get("name"))
                assert key not in found, f"duplicate {key} in {directory}"
                found[key] = "".join(element.itertext())
    return found


def placeholders(value):
    return set(re.findall(r"%(\d)\$[sd]", value))


def sources():
    return [p for p in ROOT.rglob("*.kt") if "test" not in p.relative_to(ROOT).parts[0].lower()]


class Localization(unittest.TestCase):
    def test_english_and_persian_define_the_same_resources(self):
        self.assertEqual(set(resources("values")), set(resources("values-fa")))

    def test_english_resources_contain_no_persian_text(self):
        bad = [name for (_, name), value in resources("values").items() if PERSIAN.search(value)]
        self.assertEqual([], bad)

    def test_every_referenced_resource_exists(self):
        defined = {(tag, name) for tag, name in resources("values")}
        missing = []
        for path in sources():
            for kind, name in re.findall(r"(?<![\w.])R\.(string|plurals|array)\.(\w+)", path.read_text("utf-8")):
                if (kind, name) not in defined:
                    missing.append(f"{path.name}: R.{kind}.{name}")
        self.assertEqual([], missing)

    def test_call_sites_pass_every_placeholder(self):
        english, persian = resources("values"), resources("values-fa")
        call = re.compile(r"getString\(R\.string\.(\w+)")
        problems = []
        for path in sources():
            text = path.read_text("utf-8")
            for match in call.finditer(text):
                key = ("string", match.group(1))
                if key not in english:
                    continue
                needed = max((int(n) for n in placeholders(english[key]) | placeholders(persian[key])), default=0)
                depth, commas, i = 1, 0, match.end()
                in_string = False
                while depth and i < len(text):
                    char = text[i]
                    if char == '"' and text[i - 1] != "\\":
                        in_string = not in_string
                    elif not in_string:
                        depth += char in "([{"
                        depth -= char in ")]}"
                        commas += char == "," and depth == 1
                    i += 1
                if needed and commas < needed:
                    problems.append(f"{path.name}: {match.group(1)} needs {needed}, got {commas}")
        self.assertEqual([], problems)

    def test_admin_strings_stay_out_of_the_public_resources(self):
        def names(paths):
            return {n for p in paths for n in re.findall(r"R\.(?:string|plurals)\.(\w+)", p.read_text("utf-8"))}
        admin_only = names((ROOT / "admin").rglob("*.kt")) - names((ROOT / "main").rglob("*.kt"))
        public = {e.get("name") for p in (RES / "values").glob("*.xml") for e in ET.parse(p).getroot()}
        self.assertEqual(set(), admin_only & public)

    def test_no_inline_language_pairs(self):
        offenders = {p.name for p in sources() if PAIR.search(p.read_text("utf-8"))}
        self.assertEqual(set(), offenders - NOT_YET_MIGRATED)
        self.assertEqual(set(), NOT_YET_MIGRATED - offenders, "remove migrated files from the list")

    def test_bilingual_builders_read_the_language_they_are_asked_for(self):
        """Stored notifications keep a Persian and an English text, whatever the app language is."""
        base = ROOT / "main" / "java" / "ir" / "hamedan" / "budgetmanagement"
        worker = (base / "worker" / "DebtDueReminderWorker.kt").read_text("utf-8")
        notifier = (base / "data" / "notification" / "DeviceSecurityNotifier.kt").read_text("utf-8")
        amount = worker[worker.index("fun amountText("):worker.index("fun toPersianDigits(")]
        self.assertNotIn("localizedResources()", amount)
        for language in ("fa", "en"):
            self.assertIn(f'whenPhrase(context.localizedResources("{language}")', notifier)

    def test_array_translations_have_the_same_length(self):
        def lengths(directory):
            return {a.get("name"): len(a) for p in (RES / directory).glob("*.xml")
                    for a in ET.parse(p).getroot() if a.tag == "string-array"}
        self.assertEqual(lengths("values"), lengths("values-fa"))


if __name__ == "__main__":
    unittest.main()
