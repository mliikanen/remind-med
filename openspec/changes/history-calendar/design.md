# Design

## Context

See proposal.md for why. Most of it exists already:

- `dose` in the alarm database has every recorded dose, and nothing removes old ones. `AlarmState` holds only those of the last 33 days, so the history can't come from there.
- `doseDetails` has what each dose was called. It is written before a med is changed or deleted. Until then the name comes from the med itself, as `MedStore.detailsOf(dose, schedules)` does.
- At the first sync after signing in, the phone gets all doses of the account. Old ones are stored without passing through the state (`Received.older`).

After the app couldn't run, missed doses are recorded for the last 31 days at most (`Plan.due`). A phone that was off for longer has days without records, which look like days without doses.

## Goals / Non-Goals

**Goals:**
- The history only reads. Nothing in it can change an answer or disturb a reminder.
- Only the shown month is in memory, however long the history gets.

**Non-Goals:**
- Filling in days that were never recorded.

## Decisions

### 1. A repository of its own

`History` gives the screen what it needs: `month(month): Flow<MonthRecord>`, with the doses by day and the first month on record. The list of days (#60) can use the same. It gets the engine, the meds and a signal that something changed. `Reminders` is about the present and has as many functions as detekt allows.

The signal is the engine's state together with the counter that `Reminders` raises after each edit. The state alone isn't enough: old doses from another phone are saved without changing it.

*Alternative:* more days in `AlarmState`. Every alarm would load and compare them.

### 2. Two queries, without an index

One query gets the doses planned in a month, the other the first planned day. The names come from `doseDetails` for the same days, and otherwise from the med. The queries read the whole table, as the existing one does at every start: 5 meds twice a day for 5 years are about 18,000 short rows. They run off the main thread. The engine's lock is held for the doses only, as it is for `recorded`, so an alarm can wait for one such query at most.

*Alternative:* an index on `planned`. It needs a migration of the database that the alarms depend on. It can come later if this is ever slow, which 3.1 measures.

### 3. The time zone of an answer

`Dose` gets `answeredZone`, the name of a time zone such as `Asia/Tokyo`, which `ReminderRules.answer` sets from the phone along with `answeredAt`. Together they give the local date and time. `answeredAt` stays the moment in UTC, and alone decides which answer counts and how long others wait.

- **On the phone:** a new column in `dose`, empty for answers given before. Migration `8.sqm`.
- **In the account:** a new field of the dose, without a new `schema`. An older app that ignores it does nothing wrong, and it sends only answers of its own, which don't have the field. This follows docs/firebase.md.
- **Empty, or a name that this phone doesn't know:** the history uses the phone's present time zone. Nothing old is filled in, as the phone can't know where it was.

*Alternative:* saving the local date and time. That is enough for this change, but the time zone couldn't be shown later (#61), and could never be added to answers given meanwhile.

### 4. What a day's mark means

The worst of the day counts: missed, then skipped, then taken. Today has no mark, as it isn't over, and Today shows how it is going. The day is the one that the dose was planned for, as on Today, and not the day it was answered.

Days on which everything was taken have to stand out as a row of the same mark, as that is what the overview is for. The screen doesn't count them or comment on them.

A plain function without Android works out the marks from the doses.

### 5. The screen

`HistoryNavKey`, `HistoryScreen` and `HistoryProcessor`, which uses `History` for the doses, `Reminders` for today's date, and `Accounts` for the account button.

- **State:** today, the month shown, the chosen day, the first month, the mark of each day, and the doses of the chosen day in groups, as Today has them. The month and the day survive a rotation and a restart of the process.
- **Intents:** `Show`, `ShowEarlier`, `ShowLater`, `Choose(day)`, `OpenSettings`.
- **Side effects:** `ShowSettings`.

The processor ignores months outside the record and days after today, and doesn't rely on the buttons being disabled. While today is chosen, the choice follows the date.

### 6. Our own calendar grid

Seven columns, built from Compose's rows, with the month and two arrow buttons above. Each day is at least 48 dp high and as wide as its column, and has its number with the mark below it. The chosen day is filled, and today has an outline. Marks are the icons that Today uses for taken and missed, and a dash for skipped, as Today has the same cross for both now. Today gets the dash too, so that the screens agree.

With large text the day's number grows and the row with it. The whole screen scrolls.

*Alternatives:* Material's `DatePicker` can't show marks on its days. A calendar library would be one more dependency for a grid of at most 42 cells. Swiping between months can be added later.

### 7. Three main screens

`MainBar` gets the screen that is shown instead of `isToday`. Today stays the start of the back stack. Going from Meds to History or back replaces the top of the stack, so that Back always leads to Today, as it does from Meds now.

### 8. Tests

The logic is in processor tests without Android, and what the user sees is in screen tests with the test's own clock. Two pictures with their dark versions: a month with every mark, and large text. No new Maestro flow: nothing here depends on the platform, and `launch` goes through the navigation bar already if it does at all.

## Risks / Trade-offs

- [A day without records looks like a day without doses] → The list says "No doses recorded", which is true for both.
- [A missed dose can't be corrected here] → A change of its own, if it turns out to be needed. The list is the natural place for it.
- [Answers given before this change can have odd times after a journey] → Their time zone isn't on record. The day and the planned time are right, and no new answers get this.
- [Names of meds are on one more screen] → It opens only on an unlocked phone, as Today does.
