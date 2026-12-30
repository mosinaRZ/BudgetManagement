#!/bin/sh
# Launches the signed release APK on a connected device/emulator and fails if it crashes.
# Opening the app loads libsqlcipher and opens the Room database, so missing keep rules show here.
#   ./gradlew assembleRelease && sh scripts/release-smoke.sh
# The app must not already be installed with a different signature. Existing data is kept.
set -eu
PKG=ir.hamedan.budgetmanagement
APK="${1:-app/build/outputs/apk/store/release/app-store-release.apk}"

adb install -r "$APK"
adb logcat -c
adb shell am force-stop "$PKG"
adb shell am start -W -n "$PKG/.MainActivity"
sleep "${SMOKE_SECONDS:-15}"

crash="$(adb logcat -d -b crash)"
errors="$(adb logcat -d | grep -E 'UnsatisfiedLinkError|NoSuchFieldError|NoSuchMethodError|ClassNotFoundException' || true)"
if ! adb shell pidof "$PKG" >/dev/null || printf '%s' "$crash" | grep -q "$PKG"; then
  printf '%s\n%s\n' "$crash" "$errors"
  echo "RELEASE SMOKE TEST FAILED" >&2
  exit 1
fi
[ -z "$errors" ] || printf 'Review these log lines:\n%s\n' "$errors"
echo "Release smoke test passed."
