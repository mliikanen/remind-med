#!/usr/bin/env bash
# Runs Maestro flows by area on a running emulator with the `fake` flavor's release installed (see ../README.md).
#   run.sh launch          one area        run.sh launch alarm    several        run.sh --all    every area
# An area is manifests/<area>.yaml (the flows of <area>/ in order), <area>/run.sh (steps that need adb), or both.
# With several devices connected, choose one with ANDROID_SERIAL.
set -euo pipefail
cd "$(dirname "$0")"
export PATH="$PATH:$HOME/Android/Sdk/platform-tools"

AREAS="launch notes scan sync grouping alarm snooze readiness recovery"
# Needs another app and the label in front of the camera, so it isn't part of --all (docs/test-strategy.md).
EXTRA="real"

usage() { echo "usage: run.sh <area>... | --all   (areas: $AREAS; by itself: $EXTRA)"; exit 2; }
[ $# -gt 0 ] || usage
# For CI, which gives each area a machine of its own (.github/workflows/maestro.yml).
if [ "$1" = "--list" ]; then echo "$AREAS $EXTRA"; exit; fi
if [ "$1" = "--all" ]; then read -ra areas <<< "$AREAS"; else areas=("$@"); fi
for area in "${areas[@]}"; do [[ " $AREAS $EXTRA " == *" $area "* ]] || { echo "unknown area: $area"; usage; }; done

if [ -z "${ANDROID_SERIAL:-}" ]; then
  ANDROID_SERIAL="$(adb devices | awk '$2 == "device" && /^emulator-/ { print $1; exit }')"
  [ -n "$ANDROID_SERIAL" ] || { echo "no running emulator (set ANDROID_SERIAL to use a phone: the flows clear the app's data)"; exit 1; }
fi
export ANDROID_SERIAL
# The flows expect no screen lock, so that they can open the app again; the power key still turns the screen off.
adb shell locksettings set-disabled true >/dev/null
adb shell settings put system time_12_24 24
# Typing into the emulator hides the on-screen keyboard from then on, and then `hideKeyboard` in a flow goes back instead.
adb shell settings put secure show_ime_with_hard_keyboard 1
adb shell am force-stop com.google.android.inputmethod.latin
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard

for area in "${areas[@]}"; do
  echo "== $area"
  if [ -f "manifests/$area.yaml" ]; then maestro --device "$ANDROID_SERIAL" test --config="manifests/$area.yaml" .; fi
  if [ -f "$area/run.sh" ]; then "./$area/run.sh"; fi
done
