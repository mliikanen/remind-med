# Proposal

## Why

Android lets the user turn off full-screen alarms for the app. Reminders then ring as a notification only. That mostly works, but the specs promise a ringing screen and volume keys that aren't there, and the warning on Today doesn't say what is lost.

## What Changes

- The specs describe both ways of ringing: with full-screen alarms allowed, the ringing screen opens by itself, as now. Without, the notification is the alarm: it rings and vibrates the same, offers snooze, and opens the ringing screen when tapped, also on a locked phone.
- The volume and power buttons snooze only while the ringing screen is showing. Without full-screen alarms that is after the user has tapped the notification. Nothing tries to catch the keys before that.
- The warning on Today says what stops working: the screen stays dark, and the buttons don't snooze until the notification is tapped.
- That warning gets a softer color than the others. The error color is for what can make the user miss a reminder: notifications that are off, and the alarm volume at its lowest. Those come first.
- Tests cover ringing without the permission, which only the sound was tested for.

The notification gets no "Take all" button (design decision 2).

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `reminder-alarm`: taking over a locked phone depends on full-screen alarms being allowed, and what happens without them is added.
- `reminder-snooze`: the volume keys need the ringing screen.
- `alarm-readiness`: the warning says what stops working, and looks less serious than those about missing a reminder.

## Impact

- The warnings on Today in `androidApp`. How the app rings stays as it is.
- Screen tests, and the Maestro area `readiness`, which has the emulator's lock screen and the permission to test with.
