#!/usr/bin/env bash
# Phone settings that only adb can change, and what the app does about them.
cd "$(dirname "$0")"; source ../device.sh
VOLUME="$(adb shell cmd media_session volume --stream 4 --get | grep -oP 'volume is \K[0-9]+')"
# Also after a failure: a PIN left behind would fail every later test. Each step runs whatever became of the one before it.
clean_up() {
  adb shell locksettings clear --old 1234 >/dev/null 2>&1 || true
  adb shell locksettings set-disabled true >/dev/null 2>&1 || true
  adb shell appops set $APP USE_FULL_SCREEN_INTENT default || true
  adb shell cmd audio set-volume 4 "$VOLUME" >/dev/null || true
}
trap clean_up EXIT

FULL_SCREEN="Full-screen alarms are not allowed. Reminders still ring, but the screen stays dark, and the volume and power buttons don't snooze until you tap the notification."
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

# Locked, without full-screen alarms: only the notification shows. The keys snooze once it has opened the ringing screen.
start "--ei snoozeSeconds 12 --es reminders '7: Iron'"
adb shell appops set $APP USE_FULL_SCREEN_INTENT deny
adb shell locksettings set-disabled false >/dev/null
adb shell locksettings set-pin 1234 >/dev/null
adb shell input keyevent SLEEP
locked() { adb shell dumpsys window | grep -q 'isKeyguardShowing=true'; }
within 25 sounding || fail "silent on a locked phone"
adb shell input keyevent WAKEUP
within 10 shows "Time for your meds" || fail "the notification isn't on the lock screen"
! is_open "ringing-screen" || fail "the ringing screen opened by itself"
adb shell input keyevent VOLUME_DOWN; adb shell input keyevent VOLUME_UP; sleep 1
sounding || fail "a volume key snoozed without the ringing screen"
tap "Time for your meds"
within 10 is_open "ringing-screen" || fail "the notification doesn't open the ringing screen"
locked || fail "the phone was unlocked"
tap "Taken"
sleep 2; sounding || fail "answered without the PIN"
adb shell input keyevent BACK
within 10 is_open "ringing-screen" || fail "the ringing screen isn't back after cancelling"
sounding || fail "cancelling ended the alarm"
adb shell input keyevent VOLUME_DOWN
within 5 silent || fail "a volume key doesn't snooze on the ringing screen"
ok "without full-screen alarms the notification opens the ringing screen on a locked phone"

# It returns, and the PIN records the answer.
within 25 sounding || fail "silent after the snooze"
adb shell input keyevent WAKEUP
within 10 shows "Time for your meds" || fail "the notification isn't back"
tap "Time for your meds"
within 10 is_open "ringing-screen" || fail "the ringing screen doesn't open again"
tap "Taken"
enter_pin 1234
within 10 silent || fail "still ringing after the answer and the PIN"
open_app
within 10 shows "Nothing due" || fail "the answer wasn't recorded"
ok "a locked phone takes an answer with the PIN, and not without"
adb shell pm clear $APP >/dev/null
