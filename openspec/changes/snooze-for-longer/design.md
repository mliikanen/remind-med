# Design

## Context

See proposal.md for why. `Phase.Snoozed` keeps when the snooze ends, the number of presses and the time of the last one. Its length is the presses times 10 minutes, 6 presses at most. The ringing screen closes 3 seconds after a snooze, and stays open while an answer waits for the PIN.

## Goals / Non-Goals

**Goals:** any length up to 4 hours, in at most four taps, on a locked phone too.

**Non-Goals:**

- A snooze for one med of a reminder. The reminder is snoozed as a whole, as now.
- Remembering the last chosen length, or settings for the three lengths.
- Changing the length of a snooze that is running, other than on the ringing screen before it closes.

## Decisions

### 1. A snooze has a length

`Phase.Snoozed` keeps `length` instead of `presses`, and `ReminderRules.snooze` takes an optional length. With one, the snooze is set to that length, counted from now, whatever was set before. Without one it is a press, as now: 10 minutes, or 10 more within 3 seconds, up to 60. A press never shortens a longer snooze. Lengths are kept between 5 minutes and 4 hours by the rules, not only by the screen.

The saved column `presses` becomes `length` in milliseconds. The migration turns the presses of a running snooze into their length.

*Alternative:* count a longer snooze as more presses. Then 45 minutes isn't possible.

### 2. Three buttons and "Other"

`SnoozeButtons` replaces `SnoozeButton` on both screens: 10 min, 30 min and 1 h in a row, equally large, and **Other** below them. They wrap onto more rows with large text. Screen readers say "Snooze 30 minutes". The row stays in reach below the meds, which scroll.

### 3. The selector

A dialog with the hours 0 to 4 and the minutes in steps of 5 as buttons to choose from, all visible at once. That is two taps for any length, without scrolling a wheel or typing on a locked phone. It starts at 2 hours. With 4 hours the minutes are 0, and 0 hours with 0 minutes can't be chosen.

*Alternatives:* Android's time picker asks for a time of day and has no lengths. Wheels look familiar, but are slower, and hard with a screen reader.

Opening it snoozes for 10 minutes at once. **Snooze** sets the chosen length, counted from then. **Cancel** keeps the 10 minutes, as the screen then shows. The ringing screen stays open as long as the selector is. If the 10 minutes end before that, the reminder rings again and the selector closes, so that the volume buttons reach the ringing screen.

### 4. The screens

- **State:** `RingingState` and `TodayState` get `choosing: SnoozeChoice?`, the hours and minutes chosen so far, or null while the selector is closed. It survives turning the phone.
- **Intents:** `Snooze(SnoozeIntent)` in both contracts. `SnoozeIntent` is a press, a length, or one of opening, picking in, confirming and cancelling the selector. What they do is shared, not written twice.
- **Side effects:** none new.
- **Repository:** `Reminders.snooze(intent, choice)`.

## Risks / Trade-offs

- [A med that matters at its time waits up to 4 hours because of others] → the user chose to have quiet, and the screens show what waits.
- [Turned off during a snooze of 4 hours] → the 12-hour rule counts from when the med was due, not from the end of the snooze.
- [Four buttons take room from the meds] → the meds scroll. Pictures with many meds and with large text show whether it is usable.
