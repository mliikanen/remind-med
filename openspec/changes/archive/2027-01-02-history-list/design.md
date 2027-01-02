# Design

## Context

See proposal.md for why. `History.month(month)` already gives the screen all it needs: today, the first month on record, and the doses of each day with their names, planned times and outcomes. `HistoryProcessor` keeps the month and the chosen day, and goes from month to month.

## Goals / Non-Goals

**Goals:**
- A month of several meds is read through by scrolling, without opening anything.
- One source for both views, so that they can't disagree.

**Non-Goals:**
- More than one month in memory.

## Decisions

### 1. One month at a time, like the calendar

The list uses the same month, arrows and limits. The two can be switched at any point without losing the place, and nothing new is read.

*Alternative:* one long list that loads more while scrolling. It needs paging, and a way to get to a month quickly. "How was December" is also an easy question to go through with somebody.

### 2. Worked out from the month

`HistoryMonth.entries()` is a plain function beside `taken()`. It makes a list of either a day, with its count and its meds by outcome, or a span of days without records. In the first month on record it ends at the first day that has doses, as there is nothing before it. No change to `History` or to the stores.

The doses of a group are in the order of their planned times, and those of the same med are joined. Meds are told apart by ID and by name, so that one renamed during the day is named as it was each time.

### 3. Missed first

Long rows of taken doses would hide what the two want to talk about. So missed and skipped come first and have a line each with the error and the normal text colour, and taken comes last in a quieter one. The word stands before each group.

Amounts and the times of the answers are left out: with them a day with five meds fills half a screen. They are on the calendar.

*Alternative:* every dose with its time, as the calendar lists them. It is complete, but a month would be about 150 rows with five meds, in which the missed ones have to be looked for.

### 4. State and intents

- `HistoryState` gets the entries, which the processor works out along with each month, and `isList`, which survives a rotation and a restart of the process like the month does.
- `ShowAs(isList)` switches, and keeps the month and the chosen day.

History opens on the calendar each time, as that is the user's own everyday view and the list is for now and then. Remembering it would need a saved setting. It can be added if the switch turns out to be a nuisance.

### 5. The screen

Material's segmented buttons are above the month, in both views. All of it scrolls in one column, as now: a month has at most 31 entries. Switching starts from the top.

Each day is a card with the date as its heading, "Today" where it applies, and how many were taken. Screen readers read a card as one text, and can go from heading to heading. A span without records is a plain line.

Nothing in the list can be tapped. Opening a day on the calendar would lose the place in the middle of going through the list.

### 6. Tests

`entries()` and the processor have tests without Android. One screen test shows the list, and turns the phone. Pictures: a month with every kind of entry, light and dark, and with large text. No new Maestro flow.

## Risks / Trade-offs

- [A med that isn't taken daily makes many gaps] → Each is one short line, and true: no doses were recorded.
- [Somebody else sees the whole month] → The user opens it for them, on an unlocked phone.
