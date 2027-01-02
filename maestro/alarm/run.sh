#!/usr/bin/env bash
# Reminders during a real call of Android, which only the emulator can pretend.
#   run.sh                 every scenario        run.sh due_in_call    some
cd "$(dirname "$0")"; source ../device.sh
CALLER=5551234

calls() { adb emu gsm "$1" "$CALLER" >/dev/null; }
in_call() { adb shell dumpsys telecom | grep -q "state=ACTIVE"; }
hang_up() { adb emu gsm cancel "$CALLER" >/dev/null 2>&1 || true; }
trap hang_up EXIT

take_call() {
  calls call
  sleep 3
  calls accept
  within 10 in_call || fail "the call wasn't answered"
}

due_in_call() {
  start "--es reminders '12: Iron'"
  take_call
  within 20 noticed || fail "no notification during the call"
  sleep 2; silent || fail "the alarm sounds during the call"
  # Android opens the ringing screen only if the phone isn't in use.
  adb shell input keyevent KEYCODE_SLEEP
  hang_up
  within 10 sounding || fail "the alarm doesn't sound after the call"
  within 10 shows "The volume and power buttons or power button for 10 minutes. Then volume up adds 5 minutes, and volume down takes off 5." || fail "the ringing screen doesn't show"
  tap "Taken"
  within 5 silent || fail "still sounding after the answer"
  ok "a reminder that comes due during a call rings after it"
}

answered_call() {
  start "--es reminders '4: Iron'"
  within 15 sounding || fail "not ringing"
  take_call
  within 3 silent || fail "the alarm sounds during the call"
  hang_up
  within 10 sounding || fail "the alarm doesn't sound after the call"
  tap "Taken"
  within 5 silent || fail "still sounding after the answer"
  ok "an answered call silences the alarm until it ends"
}

noticed() { adb shell dumpsys notification --noredact | grep -q "Waits for your call to end"; }

[ $# -gt 0 ] || set -- due_in_call answered_call
for scenario in "$@"; do "$scenario"; done
adb shell pm clear "$APP" >/dev/null
