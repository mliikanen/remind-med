# Proposal

## Why

The app records every dose as taken, skipped or missed and keeps it, but shows only today's. There is no way to see whether yesterday's evening dose was taken, or how the last weeks went (#11).

The calendar is an overview for the user: at a glance it shows how regularly the meds have been taken, which helps to keep that up. Going through the days with somebody else, such as a caretaker, is easier from a list, which is a change of its own (#60).

## What Changes

- A third main screen, **History**, beside Today and Meds.
- It shows **one month as a calendar**. Each day with doses has its number in a circle: open if none is taken, half filled if some are, and filled if all are. That goes for past days, today and the coming days of this month. Today has a brighter colour, and coming days are fainter than past ones.
- **Tapping a day** lists its doses below the calendar: name, amount, and whether each was taken, skipped or missed, with the time of the answer, or is still to come.
- The arrows beside the month go back to the first month with a recorded dose, and forward to the present one.
- **Times stay as they were.** From now on each answer is saved with the time zone in which it was given, and shown in its local time, so that the history looks the same after a journey and on every phone.
- It shows what is on record already, also from before this change, for deleted meds, and from the user's other phones.

**Out of scope**

- The same history as a list of days (#60).
- Changing an old answer, such as a missed dose that was taken after all. It needs rules of its own for the other phones and for meds taken on their own.
- Showing the time zone itself (#61). It is saved from now on.
- Extra and early doses (#13).
- Statistics, and exporting or printing the history.
- Coming months. Meds shows when each med is next.

## Capabilities

### New Capabilities

- `dose-history`: what the user can see of the doses of each day.

### Modified Capabilities

- `account`: the account button is on every main screen, of which there are now three.

## Impact

- `androidApp`: a new screen with its processor, a new repository for the history, two queries, the navigation bar and the strings.
- One new value is saved with each answer, and sent to the account. It needs a migration of the alarm database. Firestore's rules stay as they are, and older versions of the app ignore the value.
- No new dependency.
- When reminders ring, and which of two answers counts, doesn't change.
