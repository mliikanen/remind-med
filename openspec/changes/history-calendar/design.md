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

`History` gives the screen what it needs: `month(month): Flow<HistoryMonth>`, with the doses of each day and the first month on record. The list of days (#60) can use the same. `Reminders` is about the present and has as many functions as detekt allows.

Past days come from the database. Today and the coming days come from `Overview`, which has the plan already and shows Today the same way. The overview is also the signal to read again: `Reminders` makes a new one after each answer, each edit, old doses from another phone, and every minute.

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

### 4. What a day's circle means

Taken doses out of all doses of the day: none, some or all. Skipped and missed look the same here, and the list tells them apart. The day is the one that the dose was planned for, as on Today, and not the day it was answered.

Days on which everything was taken have to stand out as a row of filled circles, as that is what the overview is for. The screen doesn't count them or comment on them.

### 5. The screen

`HistoryNavKey`, `HistoryScreen` and `HistoryProcessor`, which uses `History` for the doses and today's date, and `Accounts` for the account button.

- **State:** today, the month shown, the chosen day, the first month, and the doses of each day in groups, as Today has them. How much of a day is taken is worked out from those. The month and the day survive a rotation and a restart of the process.
- **Intents:** `Show`, `ShowEarlier`, `ShowLater`, `Choose(day)`, `OpenSettings`.
- **Side effects:** `ShowSettings`.

The processor ignores months outside the record, and doesn't rely on the buttons being disabled. While today is chosen, the choice follows the date.

### 6. Our own calendar grid

Seven columns, built from Compose's rows, with the month and two arrow buttons above and the names of the weekdays. The first day of the week comes from the phone's settings, which Android adds to the locale (`WeekFields.of(locale)`).

Each day is at least 48 dp high and as wide as its column, with its number inside the circle. A half filled circle is filled on the side where reading starts, and the number changes colour where the fill ends, as in the bar of a snooze. Past days use the theme's main colour, coming days its faint outline colours, and today the accent colour, which stands out also in Android's muted themes. The chosen day has a rounded background behind its circle.

With large text the circle grows with the number as far as the column allows. The whole screen scrolls.

*Alternatives:* Material's `DatePicker` can't show marks on its days. A calendar library would be one more dependency for a grid of at most 42 cells. Swiping between months can be added later.

### 7. Three main screens

`MainBar` gets the screen that is shown instead of `isToday`. Today stays the start of the back stack. Going from Meds to History or back replaces the top of the stack, so that Back always leads to Today, as it does from Meds now.

### 8. Tests

The logic is in processor tests without Android, and what the user sees is in screen tests with the test's own clock. Two pictures with their dark versions: a month with every kind of day, and large text. No new Maestro flow: nothing here depends on the platform, and `launch` goes through the navigation bar already if it does at all.

## Risks / Trade-offs

- [A day without records looks like a day without doses] → The list says "No doses recorded", which is true for both.
- [A missed dose can't be corrected here] → A change of its own, if it turns out to be needed. The list is the natural place for it.
- [Answers given before this change can have odd times after a journey] → Their time zone isn't on record. The day and the planned time are right, and no new answers get this.
- [Names of meds are on one more screen] → It opens only on an unlocked phone, as Today does.
