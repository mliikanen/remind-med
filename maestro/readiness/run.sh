#!/usr/bin/env bash
# Phone settings that only adb can change, and what the app does about them.
cd "$(dirname "$0")"; source ../device.sh
VOLUME="$(adb shell cmd media_session volume --stream 4 --get | grep -oP 'volume is \K[0-9]+')"
trap 'adb shell appops set $APP USE_FULL_SCREEN_INTENT default; adb shell cmd audio set-volume 4 $VOLUME >/dev/null' EXIT

FULL_SCREEN="Full-screen alarms are not allowed, so reminders can't show over the lock screen."
LOW="The alarm volume is at its lowest, so you may not hear reminders."

start
! shows "Fix" || fail "a warning without a problem"
adb shell appops set $APP USE_FULL_SCREEN_INTENT deny
adb shell cmd audio set-volume 4 1 >/dev/null
adb shell input keyevent HOME; sleep 1; open_app
within 5 shows "$FULL_SCREEN" || fail "no warning about full-screen alarms"
shows "$LOW" || fail "no warning about the volume"
adb shell appops set $APP USE_FULL_SCREEN_INTENT default
adb shell cmd audio set-volume 4 "$VOLUME" >/dev/null
adb shell input keyevent HOME; sleep 1; open_app; sleep 1
! shows "Fix" || fail "a warning stays after its problem was fixed"
ok "warnings come and go with their problems"

# Neither notifications nor full-screen alarms: it must still sound, and be answerable in the app.
start "--es reminders '8: Iron'"
adb shell appops set $APP USE_FULL_SCREEN_INTENT deny
adb shell pm revoke $APP android.permission.POST_NOTIFICATIONS  # also ends the process
adb shell input keyevent POWER
within 25 sounding || fail "silent without the permissions"
adb shell input keyevent KEYCODE_WAKEUP; adb shell wm dismiss-keyguard; open_app
if shows "Continue"; then tap "Continue"; sleep 1; adb shell input keyevent BACK; fi
within 5 shows "Taken" || fail "can't be answered in the app"
tap "Taken"
within 5 silent || fail "still ringing after the answer"
ok "a reminder sounds and can be answered without the permissions"
adb shell pm clear $APP >/dev/null
