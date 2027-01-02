#!/usr/bin/env bash
# Getting alarms back after the app or phone was not running: what Maestro can't do itself.
#   run.sh                 every scenario        run.sh kill update    some
cd "$(dirname "$0")"; source ../device.sh
APK=../../androidApp/build/outputs/apk/fake/debug/androidApp-fake-debug.apk

# Also after a failure: a PIN left behind would fail every later test.
clean_up() {
  adb shell locksettings clear --old 1234 >/dev/null 2>&1 || true
  adb shell locksettings set-disabled true >/dev/null 2>&1 || true
}
trap clean_up EXIT

# Reminders missed while off: the latest rings before the first unlock, without med names.
restart_locked() {
  adb shell locksettings set-pin 1234 >/dev/null
  start "--ei lateSeconds 1 --es reminders '12: Iron; 15: Vitamin D, Magnesium'"
  within 10 scheduled || fail "nothing scheduled before the restart"
  reboot
  within 30 sounding || fail "not ringing after the restart"
  within 15 shows "Skip all" || fail "the ringing screen doesn't show"  # the notification has no such button
  shows "2 meds due" || fail "the number of meds doesn't show"
  shows "1 earlier reminder was missed" || fail "the missed reminder isn't mentioned"
  ! screen | grep -qE 'Vitamin|Magnesium|Iron' || fail "med names show before the first unlock"
  tap "Take all"
  sleep 2; sounding || fail "answered without the PIN"
  enter_pin 1234
  within 10 silent || fail "still ringing after take all and the PIN"
  clean_up
  ok "after a restart the latest missed reminder rings, without names, and is answered with the PIN"
}

# Nothing of the account can be used before the first unlock. The alarm doesn't need it, and the sync goes on afterwards.
restart_signed_in() {
  adb shell locksettings set-pin 1234 >/dev/null
  start "--es reminders '20: Iron'"
  tap "Meds"; sleep 1; tap "Settings"; sleep 1; tap "Sign in with Google"
  within 10 shows "Signed in as anna@example.com" || fail "not signed in"
  reboot
  within 30 sounding || fail "not ringing after the restart"
  within 15 shows "Skip all" || fail "the ringing screen doesn't show"
  tap "Take all"
  enter_pin 1234
  within 10 silent || fail "still ringing after the answer and the PIN"
  open_app; sleep 1; tap "Meds"; sleep 1; tap "Settings"
  within 10 shows "Signed in as anna@example.com" || fail "signed out by the restart"
  sent() { ! shows "Changes on this phone are waiting to be sent."; }
  within 20 sent || fail "the answer wasn't sent after the unlock"
  ! adb logcat -d -b crash | grep -q "$APP" || fail "the app crashed: see adb logcat -b crash"
  clean_up
  ok "a signed-in phone rings before the first unlock, and syncs after it"
}

# A running snooze is neither shortened nor lost.
restart_snoozed() {
  start "--ei snoozeSeconds 50 --es reminders '3: Iron'"
  within 15 sounding || fail "not ringing"
  tap "Snooze 0 minutes"
  within 5 silent || fail "the snooze didn't silence it"
  local due; due="$(next_alarm)"
  reboot
  within 20 scheduled || fail "nothing scheduled after the restart"
  [ "$(next_alarm)" = "$due" ] || fail "the snooze moved from $due to $(next_alarm)"
  silent || fail "rings during the snooze"
  within 60 sounding || fail "doesn't ring after the snooze"
  ok "a snooze survives a restart"
}

# Meds that wait for one taken on its own ring when the wait was to end, not later.
restart_waiting() {
  start "--es reminders '4: Thyroxine/50; 6: Iron, Zinc'"
  within 15 sounding || fail "not ringing"
  within 10 shows "2 more meds wait until you have taken this one" || fail "the waiting meds aren't mentioned"
  tap "Taken"
  within 5 silent || fail "the others ring during the wait"
  local due; due="$(next_alarm)"
  reboot
  within 20 scheduled || fail "nothing scheduled after the restart"
  [ "$(next_alarm)" = "$due" ] || fail "the end of the wait moved from $due to $(next_alarm)"
  silent || fail "rings during the wait"
  within 60 sounding || fail "doesn't ring after the wait"
  ok "a wait survives a restart"
}

kill_ringing() {
  start "--es reminders '3: Iron, Zinc'"
  within 15 sounding || fail "not ringing"
  tap "Taken"
  adb shell "run-as $APP kill -9 \$(pidof $APP)"
  within 5 silent || fail "the process wasn't killed"
  within 120 sounding || fail "a crash ended the alarm"
  open_app; within 5 shows "Zinc" || fail "the unanswered med is gone"
  ! shows "Take all" || fail "the answer given before the crash is gone"
  ok "a crash while ringing doesn't end the alarm"
}

update() {
  start "--es reminders '25: Iron'"
  adb install -r "$APK" >/dev/null
  within 45 sounding || fail "doesn't ring after an app update"
  ok "a reminder rings after an app update, without opening the app"
}

force_stop() {
  start "--es reminders '4: Iron'"
  adb shell am force-stop "$APP"
  sleep 6
  silent || fail "expected silence while force stopped"
  open_app
  within 15 sounding || fail "opening the app didn't bring the reminder back"
  tap "Taken"
  within 5 silent || fail "still ringing after the answer"
  open_app; sleep 6; silent || fail "rings again after the answer"
  ok "opening the app after a force stop brings the reminder back, once"
}

time_zone() {
  local zone before; zone="$(adb shell getprop persist.sys.timezone | tr -d '\r')"
  # shellcheck disable=SC2064 # the zone as it is now
  trap "adb shell cmd alarm set-timezone $zone >/dev/null; clean_up" EXIT
  adb shell cmd alarm set-timezone Europe/Helsinki >/dev/null
  start "--es reminders '7200: Iron'"
  before="$(next_alarm)"
  adb shell cmd alarm set-timezone America/New_York >/dev/null
  moved() { [ "$(next_alarm)" = "$before" ]; }
  within 10 moved || fail "planned $before, scheduled $(next_alarm) after the time zone change"
  adb shell cmd alarm set-timezone "$zone" >/dev/null
  ok "a reminder keeps its local time in another time zone"
}

# The computer's clock is the right time to go back to.
clock() {
  right_time() { adb shell cmd alarm set-time "$(date +%s%3N)" >/dev/null; }
  trap 'right_time; clean_up' EXIT
  start "--es reminders '600: Iron'"
  sleep 2; silent || fail "rings before its time"
  adb shell cmd alarm set-time "$(date -d '+11 minutes' +%s%3N)" >/dev/null
  within 15 sounding || fail "silent after the clock moved past the planned time"
  within 5 shows "Taken" || fail "the reminder doesn't show"
  tap "Taken"; within 5 silent || fail "still ringing after the answer"
  right_time
  sleep 5; silent || fail "rings again after the clock moved back"
  [ -z "$(next_alarm)" ] || fail "an answered dose is scheduled again after the clock moved back"
  ok "a reminder follows clock changes, and an answered one doesn't return"
}

[ $# -gt 0 ] || set -- kill_ringing update force_stop time_zone clock restart_snoozed restart_waiting restart_signed_in restart_locked
for scenario in "$@"; do "$scenario"; done
adb shell pm clear "$APP" >/dev/null
