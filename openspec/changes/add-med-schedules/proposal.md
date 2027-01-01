# Proposal

## Why

The alarm works, but it can only ring for two built-in sample meds. To be useful, the app must remind about the user's own meds, at their own times, without ringing separately for meds taken around the same time.

## What Changes

- Add, edit and delete meds. Each has a name, one or more times a day, and an amount for each time.
- Four kinds of schedule: every day, chosen weekdays, every N days, and cycles of days on and days off. Each can have a start and an end date.
- Pause a med until further notice (the default) or until a chosen date.
- Meds planned within 30 minutes of each other ring as one reminder. The app shows the proposed grouping while a med is edited.
- A med can be taken on its own, with a wait before other meds. Example: a morning med rings at 07:30, and the other meds ring 30 minutes after it was taken.
- The home screen becomes **Today**, showing the day's doses, next to a new **Meds** screen.
- The sample reminder and its **Ring in 1 minute** button are removed.

**Out of scope, each a later change:**
- Marking a dose as taken before it rings, and logging extra doses of meds taken as needed. This is the next change.
- History and calendar, Google sign-in and sync, stock and refill reminders.

### Assumptions to confirm

| Assumption | Value |
|---|---|
| Grouped meds ring at | The time of the earliest one, so a med can ring up to 30 minutes early, never late |
| Exactly 30 minutes apart | Grouped |
| Either side of midnight | Not grouped |
| Wait before other meds | None, 15, 30 (default), 45, 60, 90 or 120 minutes |
| Med to be taken on its own is skipped or missed | The others don't wait for it |
| Pausing or deleting a med that is ringing | That dose is recorded as skipped |
| Cycles and "every N days" during a pause | The days keep counting |
| A time is moved after today's dose already came due | The new time starts tomorrow, so nobody is asked to take it twice |

## Capabilities

### New Capabilities

- `med-schedules`: the user's meds, when each is due, and pausing them.
- `reminder-grouping`: which doses ring together, and which ring on their own with a wait after them.
- `today`: what is due, done and coming up today.

### Modified Capabilities

- `reminder-alarm`: when a grouped dose rings, and which overlapping reminders don't ring as one.

## Impact

- Depends on `add-reliable-alarm-core`, which must be archived first, because this change modifies its specs.
- Time rules, both databases (the first ones with a migration, since testers have the previous version), the engine, home screen and test controls.
- New dependency: Navigation 3, for moving between screens with predictive back.
- New Maestro areas `meds` and `grouping`. Existing flows keep working.
