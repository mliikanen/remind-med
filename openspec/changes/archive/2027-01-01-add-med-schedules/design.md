# Design

## Context

See proposal.md for motivation. From `add-reliable-alarm-core` this builds on a pure `reconcile(state, now, zone)`, a state with a list of `planned` doses that only the sample fills, dose IDs made of med and planned local time, and two databases: one readable before the first unlock without names, one encrypted with names.

Testers already have version 2 of the app, so both databases need a migration.

## Goals / Non-Goals

**Goals:**
- Schedules keep working before the first unlock after a restart, however long the phone was off.
- All schedule, grouping and waiting rules are pure and tested on the JVM.
- Nothing a user edits can cause a second request for a dose that was already taken.

**Non-Goals:**
- Different schedules for different times of the same med. The user can add the med twice.
- A setting for the 30-minute grouping window.

## Decisions

### 1. Schedules live in the store that is readable before unlock

`alarm.db` gets the schedule: random med ID, kind, dates, times, pause, "on its own" and wait. Names and amounts stay encrypted in `med.db`.

Why: after a restart the app can work out any future dose without the user unlocking. That store already holds dose times by random ID, so this reveals no new kind of information. Alternative: plan doses some days ahead while unlocked. Rejected, because reminders would run out on a phone that stays locked.

### 2. Doses are computed, not planned ahead

`planned` leaves the state. `reconcile` instead works out from the schedules:

- **Due:** every dose of the last 31 days that isn't recorded yet and whose ring time has come. Groups are worked out first (decision 3), so a dose planned for 08:20 comes due with its group at 08:00.
- **Next wake-up:** the first ring time after now.

Why: there is no list that an edit, a time zone change or a wrong clock could leave out of date, and running it again gives the same result. Alternative: a stored "planned up to here" mark. Rejected, because setting the clock a year ahead and back would silence the app for a year.

Each time has an `effectiveFrom`, set when it is added or changed, so that earlier times don't become due. It is a local date and time like the doses, so that it means the same after travelling. Moving a time whose dose already came due today sets it to the start of tomorrow. Times have their own IDs so that a move can be recognized. An `effectiveFrom` in the future because the clock was wrong is brought back to now. Only the start-of-tomorrow case is meant to be ahead: it is at midnight, and at most two days ahead after travelling west.

A clock that was ahead for a while also leaves doses behind that came due too early. Missed ones whose time is still to come are forgotten, so that they ring then. Unanswered ones are forgotten if they are more than 26 hours away, which no travel explains.

After more than 31 days off, older doses are not recorded as missed.

### 3. Grouping is computed per local day

For one date: sort the doses of grouped meds by planned time; the first opens a group, those up to 30 minutes after it join, the next one opens a new group. A dose rings at its group's time, stored with the dose when it comes due, and the "came due while the app couldn't run" check uses that time.

Two doses of the same med are never in one group, because the later one would replace the earlier. A dose added after its group rang rings at its own time. Doses that came due keep their group's start, so changing or deleting a med that rang doesn't move the others.

Groups don't cross midnight, so the same date always gives the same groups, without depending on where the calculation starts. The form's proposal uses the same function with the draft included, so it can't promise something else than what rings.

### 4. Held doses are derived

No new phase. From the recorded doses, `reconcile` derives a gate:

- The latest taken one's `answeredAt` + wait is in the future → everything is held until then, also another dose taken on its own, and that moment is a wake-up.
- Otherwise, a dose taken on its own is due and unanswered → only the earliest such dose is asked for. All others are held.
- Otherwise nothing is held.

The reminder is then the unanswered doses that aren't held. If the reminder's set of doses becomes empty, it is quiet; when the gate opens, it starts ringing again. Because `answeredAt` is stored, the wait survives restarts.

Doses held back by the same wait count as due when it ends, so none of them is missed because the phone was off meanwhile.

The wait is stored with the dose when it comes due, so editing the med doesn't change a running wait. If the clock moves back to before the answer, the wait counts from then: never longer than its full length, and not cut short when the phone corrects its clock by a second.

A snooze belongs to the reminder being asked for. A new dose on its own ends the snooze of the others, and they ring after the wait.

### 5. Saving across two stores

Each save gives the med a new random revision. The name and amounts are added under it first, next to the old ones. Then the schedule is saved with the same revision, which makes the change count. Last, revisions that no schedule names are removed, also at the next start. If the process dies in between, either all of the change counts or nothing of it: never an alarm without a name, or an old schedule with a new amount. Deleting removes the schedule first. Before an edit is saved, details are kept for every dose that has come due, which preserves "as they were when it came due".

All edits go through the engine's serialized update, so an edit and an alarm can't interleave.

### 6. The engine loads only recent doses

Today every update rewrites all recorded doses, which would grow forever with real schedules. Instead it loads the unanswered ones and those of the last 32 days, and writes only what changed. Older rows stay in the table for the history change. If the clock moves back, the older ones are loaded too, or doses answered then would come due again.

### 7. Screens

- A navigation bar with **Today** and **Meds**. The calendar will be the third.
- The med form is a full screen: name; times with amounts; schedule kind; dates; a switch "Take on its own" with the wait. Under each time is its proposed grouping. Material 3 time and date pickers.
- A draft with its validation is a plain class, tested without Android, and is kept when the process is recreated.
- Pause is a dialog with "Until further notice" selected, and "Until a date".
- Navigation 3, with predictive back. Alternative: switching screens by hand, rejected because back behavior and saved state would be our own code.

### 8. Migration

- `alarm.db`: new schedule tables, and the ring time and wait on doses. `plannedDose` is dropped.
- `med.db`: amounts move from the med to its times.
- The sample meds are removed, as they would appear as meds the user never added. Recorded doses are kept, and unanswered ones become missed so that they don't go on ringing.

### 9. Test controls

`reminders` in the `fake` app creates real meds, each with a one-day schedule at the given second. It turns grouping off unless the flow asks for it, so existing flows keep their meaning. New arguments shorten the grouping window and the wait.

## Risks / Trade-offs

- [A grouped med rings up to 30 minutes before its time] → Shown in the form, and the med can be taken on its own.
- [A med taken on its own is never answered, so others wait] → It keeps ringing until it is taken or skipped. Its next dose makes it missed, but holds the others just the same. The app shows which meds are waiting.
- [Recomputing 31 days on each wake-up is slow] → A few hundred doses at most; a unit test with 20 meds sets a limit.
- [The migration loses data on testers' phones] → Test it against a copy of the released schema.
- [A wrong schedule rule means a missed dose] → Unit tests for each scenario, and a test that compares the next wake-up with a minute-by-minute search.

## Migration Plan

Released by merging as usual. Android doesn't allow going back to an older version without uninstalling, so a fault is fixed by a new release.
