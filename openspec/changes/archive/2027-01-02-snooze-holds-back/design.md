# Design

## Context

See proposal.md for why. When a dose comes due, the rules start ringing whatever the reminder was doing. `Phase.Snoozed` doesn't know which doses were snoozed.

## Goals / Non-Goals

**Goals:** nothing rings during a snooze, and nothing is forgotten after it.

**Non-Goals:**

- Several reminders side by side, each with its own snooze.
- A notification during a snooze. There is none today either.

## Decisions

### 1. What comes due joins without a sound

A dose that comes due during a snooze joins the reminder, and the snooze keeps its end. Then everything unanswered rings as one reminder, after the 12-hour rule as after any quiet period.

*Alternatives:* ring at once for a new med, as until now. Then a long snooze may last only minutes. Or ring for the new med alone and keep the others quiet. Then several reminders run side by side.

### 2. The snooze knows its doses

`Phase.Snoozed` keeps the doses it was set for, and lasts as long as one of them is unanswered. Once all are answered, nothing is left that the user wanted quiet for, and what had joined rings at once.

- A newer dose of a snoozed med takes its place, as it does in the reminder.
- Another press, or a new length, adds what is asked for by then.
- They are saved in a new column `snoozed`. For a snooze from before the update, it is every unanswered dose.

### 3. Meds taken on their own

Their rule stays, and applies when the snooze ends: such a med rings first and alone, whether it was snoozed itself or came due meanwhile, and the others after it is taken and its wait is over. If it is answered during the snooze, the snoozed ones ring when both the snooze and the wait are over.

### 4. The screens

They don't change. The reminder lists the new meds as soon as they are due. The time until which others wait is the later of the wait's and the snooze's end.

## Risks / Trade-offs

- [A med that matters at its time waits because of others] → the user chose to have quiet, and the app shows what waits.
- [Turned off during a snooze] → what came due meanwhile joins it too, and the snooze keeps its end.
- [An older version of the app is installed again] → not supported, as with every migration.
