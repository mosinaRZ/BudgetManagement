#!/usr/bin/env python3
"""Smoke test of a minified release build, run after `./gradlew assembleStoreRelease`.

Checks R8's mapping.txt and the APK: every class that is found BY NAME at run time (JNI, Room,
WorkManager, Glance, the manifest, navigation) must still exist under its original name, and the
SQLCipher native library must be packaged. It does not replace launching the app on a device
(scripts/release-smoke.sh).
"""
import pathlib
import re
import sys
import zipfile

ROOT = pathlib.Path(__file__).resolve().parent.parent
PACKAGE = "ir.hamedan.budgetmanagement"
FIXED = [
    "net.zetetic.database.sqlcipher.SupportOpenHelperFactory",
    "net.zetetic.database.sqlcipher.SQLiteDatabase",
    "net.zetetic.database.sqlcipher.SQLiteConnection",
    f"{PACKAGE}.data.local.AppDatabase",
    f"{PACKAGE}.data.local.AppDatabase_Impl",
    "androidx.work.impl.WorkDatabase_Impl",
    f"{PACKAGE}.BudgetApp",
    f"{PACKAGE}.MainActivity",
    f"{PACKAGE}.ui.components.BalanceWidgetReceiver",
    f"{PACKAGE}.ui.components.ToggleAmountsVisibilityAction",
    f"{PACKAGE}.ui.navigation.AppRoute",
]
ABIS = ("arm64-v8a", "armeabi-v7a")
CLASS_LINE = re.compile(r"^(\S+) -> (\S+):")


def workers(root=ROOT):
    """Every WorkManager worker declared in the sources (stored by class name on the device)."""
    directory = root / "app/src/main/java" / PACKAGE.replace(".", "/") / "worker"
    pattern = re.compile(r"class\s+(\w+)\s*\([^)]*\)\s*:\s*CoroutineWorker\(", re.S)
    return [f"{PACKAGE}.worker.{name}"
            for source in sorted(directory.glob("*.kt"))
            for name in pattern.findall(source.read_text(encoding="utf-8"))]


def mapping_problems(mapping_text, required):
    mapping = dict(m.groups() for m in map(CLASS_LINE.match, mapping_text.splitlines()) if m)
    problems = []
    for name in required:
        if name not in mapping:
            problems.append(f"{name}: removed by R8")
        elif mapping[name] != name:
            problems.append(f"{name}: renamed to {mapping[name]}")
    return problems


def apk_problems(entries):
    return [f"lib/{abi}/libsqlcipher.so is not in the APK"
            for abi in ABIS if f"lib/{abi}/libsqlcipher.so" not in entries]


def main():
    outputs = ROOT / "app/build/outputs"
    mapping = outputs / "mapping/storeRelease/mapping.txt"
    apks = sorted((outputs / "apk/store/release").glob("*.apk"))
    if not mapping.is_file() or not apks:
        sys.exit("No release build found: run ./gradlew assembleStoreRelease first.")
    found = workers()
    if not found:
        sys.exit("No workers found in the sources; this script is out of date.")
    problems = mapping_problems(mapping.read_text(encoding="utf-8"), FIXED + found)
    for apk in apks:
        if "unsigned" in apk.name:
            problems.append(f"{apk.name}: unsigned")
        with zipfile.ZipFile(apk) as archive:
            problems += apk_problems(set(archive.namelist()))
    if problems:
        sys.exit("Release smoke test FAILED:\n  " + "\n  ".join(problems))
    print(f"Release smoke test passed ({len(FIXED) + len(found)} classes, {len(apks)} APK).")


if __name__ == "__main__":
    main()
