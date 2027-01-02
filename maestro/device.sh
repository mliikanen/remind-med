# Helpers for the area scripts that need adb. Source it; ANDROID_SERIAL is set by run.sh.
set -euo pipefail
export PATH="$PATH:$HOME/Android/Sdk/platform-tools"
: "${ANDROID_SERIAL:?set ANDROID_SERIAL to an emulator: these scripts clear the app and restart the device}"
case "$ANDROID_SERIAL" in emulator-*) ;; *) echo "refusing to run on a phone: $ANDROID_SERIAL"; exit 1 ;; esac
APP=com.mikonoma.remindmed.fake
MAIN="$APP/com.mikonoma.remindmed.MainActivity"

fail() { echo "FAIL: $*"; exit 1; }
ok() { echo "ok: $*"; }
# start <am start extras>: a fresh app, with notifications allowed.
start() {
  adb shell pm clear "$APP" >/dev/null
  adb shell pm grant "$APP" android.permission.POST_NOTIFICATIONS
  # Written without the usual delay: otherwise a restart brings back what an earlier test had set (see reboot).
  adb shell appops reset "$APP" >/dev/null; adb shell appops write-settings
  adb shell input keyevent KEYCODE_WAKEUP; adb shell wm dismiss-keyguard
  adb shell "am start -W -n $MAIN $*" >/dev/null
}
open_app() { adb shell am start -W -n "$MAIN" >/dev/null; }
# Whether the alarm sound is being played, which is what matters, not only whether the service runs.
sounding() { adb shell dumpsys audio | grep -E 'AudioPlaybackConfiguration.*USAGE_ALARM' | grep -q 'state:started'; }
# within <seconds> <command>: waits for the command to succeed.
within() { local end=$((SECONDS + $1)); shift; until "$@"; do [ $SECONDS -lt $end ] || return 1; sleep 0.5; done; }
silent() { ! sounding; }
screen() { adb shell 'uiautomator dump /data/local/tmp/screen.xml >/dev/null 2>&1; cat /data/local/tmp/screen.xml'; }
shows() { screen | grep -qF "text=\"$1\""; }
# By the test tag of the screen.
is_open() { screen | grep -qF "resource-id=\"$1\""; }
# Where the middle of it is.
place_of() {
  local at; at="$(screen | grep -oP "(text|content-desc)=\"$1\".*?bounds=\"\K[^\"]+" | head -1 | tr '[],' '   ' | awk '{ print int(($1+$3)/2), int(($2+$4)/2) }')"
  [ -n "$at" ] || fail "no \"$1\" on the screen"
  echo "$at"
}
tap() { local at; at="$(place_of "$1")" || { echo "$at"; exit 1; }; adb shell "input tap $at"; }
# For buttons that a tap by mistake must not press.
hold() { local at; at="$(place_of "$1")" || { echo "$at"; exit 1; }; adb shell "input swipe $at $at 1500"; }
# Android saves a permission given by adb up to 2 seconds later, in the background, so a restart right after `start` would
# lose it: no notification, or no ringing screen. And the old session can answer for a moment after `adb reboot`, so this
# waits for another boot ID.
reboot() {
  local before; before="$(boot_id)"
  [ -n "$before" ] || fail "no boot ID"
  restarted() { local now; now="$(boot_id)"; [ -n "$now" ] && [ "$now" != "$before" ] && booted; }
  sleep 4
  adb reboot
  within 90 restarted || fail "the device didn't restart"
}
boot_id() { adb shell cat /proc/sys/kernel/random/boot_id 2>/dev/null | tr -d '\r' || true; }
# enter_pin <pin>: when Android asks for it. Its screen can't be read.
enter_pin() { sleep 1; adb shell input text "$1"; adb shell input keyevent ENTER; }
booted() { [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ]; }
scheduled() { [ -n "$(next_alarm)" ]; }
next_alarm() { adb shell dumpsys alarm | grep -A1 'Next alarm clock' | grep -oP '= \K[0-9-]+ [0-9:]+' | head -1 || true; }
