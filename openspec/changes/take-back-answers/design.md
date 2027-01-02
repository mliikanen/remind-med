# Design

## Context

See proposal.md for why. A dose has a status, and the time of its answer. Of two answers the later counts, which `Dose.givesWayTo` and the account decide by that time. An unanswered dose has no time so far, so it always gives way.

## Goals / Non-Goals

**Goals:** one way to put any answer of today right, which also works for the last med, after minutes or hours, and for answers given on another phone.

**Non-Goals:** a history of corrections. Only the last choice is kept, as now.

## Decisions

### 1. On Today, and no "Undo" on the alarm screen
Today already lists the answered doses. An "Undo" would have to go away after some seconds, which is hard with a screen reader, and after the last med it would have to keep a screen open that should close. Then Today would still be needed for whoever notices later. If correcting turns out to be wanted right on the alarm screen, it can be added on top of the same rules.

### 2. The dialog
An answered row on Today can be tapped and has a pencil at its end, so that this can be seen:

    Iron, 1 tablet                 Iron, 8:00 AM
    ------------------------       ( ) Taken
    v  Iron      Skipped  [/]  ->  (o) Skipped
                                   ( ) Not yet: remind me again
                                          [Cancel] [Save]

"Save" does nothing until another choice is made. Two deliberate taps are enough against mistakes, so nothing has to be held. Android opens the app only on an unlocked phone, so the rule that answering needs unlocking holds by itself.

- **State:** `TodayState.correcting`: the dose, its name and time, its answer, the choice, and whether it can be taken back. It closes if the dose leaves the list, as at midnight.
- **Intents:** `Correct(dose)`, `PickCorrection(choice)`, `SaveCorrection`, `CancelCorrection`. No new side effects.
- **Repository:** `Reminders.answer` for the two answers as they are, and a new `Reminders.takeBack(dose)`.

### 3. An unanswered dose can have a time
Taking back sets the status to unanswered, and the time to now. So it counts over the older answer everywhere, and gives way to a later one, by the rule there is. A dose that was never answered has no time. Alternatives: a separate field for the time of the change would let the history keep the real time of taking, but older versions of the app wouldn't compare it.

- The account already has room for it (`answer` is the status by name), and the app's present version reads it as an unanswered dose. That version rings at once instead of after a pause. So the format stays the same.
- What decides by "unanswered" now has to look at the time as well: `AlarmStore.listUnsent`, `Sync.dose` and the query `listDoses` send a dose with a time.
- A dose taken back that becomes missed keeps its time, or an old "taken" would count again.
- `DoseItem` has a time only if it is taken or skipped.

### 4. When it rings
`ReminderRules.takeBack` refuses if the med isn't in use or a later dose of it has come due. It puts an idle reminder into the pause that an unanswered one has (`Phase.Paused`), which is saved and survives a restart. A reminder that is ringing, paused or snoozed stays as it is, and the dose joins. Ringing at once was the other choice, but the alarm would start in the user's hand while they look at Today, and they can take the med meanwhile.

### 5. From other phones
`takeIn` treats it like the phone's own, with two exceptions. A dose that isn't known here is left out, as it comes due by its own schedule. One that can't be asked for any more, as in decision 4, becomes missed.

## Risks / Trade-offs

- [The time of a corrected answer is when it was corrected, so "taken at 9:00" can be an hour after the med was really taken] → It is the same for any late answer. A wait after a med taken on its own can only get longer by it, never too short.
- [Few will look for this on Today] → The pencil shows it, and the release notes say it.
- [Two phones ring again after one tap] → They did for the first reminder too, and one answer ends both.
