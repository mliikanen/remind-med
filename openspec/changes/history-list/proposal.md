# Proposal

## Why

The calendar shows at a glance how regularly the meds are taken, but it opens one day at a time. Going through a month with somebody else, such as a caretaker, is easier from a list that is read from top to bottom (#60).

## What Changes

- History gets a switch between **Calendar** and **List**. It opens on the calendar. Both show the same month, so switching keeps the one that the user went to, and the arrows work the same in both.
- The list has the days of the month, **the latest first**, from today back to the first dose on record. Coming days are only on the calendar.
- Each day says how many of its doses were taken, and names its meds in groups: **missed first, then skipped, then taken**, each with the time it was due. So a few missed doses aren't lost among many taken ones.
- Days without recorded doses are one line together, such as "January 3 – 5: no doses recorded", so that a gap is clear but short.
- **Tapping a day** opens it on the calendar, with the amounts and the times of the answers.

Roughly:

```
   [ Calendar | (List) ]
   <     January 2027     >

   Mon, January 11 · Today      1 of 2 taken
     Upcoming   Magnesium 20:00
     Taken      Iron 8:00

   Sun, January 10              2 of 4 taken
     Missed     Magnesium 20:00
     Skipped    Zinc 12:00
     Taken      Iron 8:00 and 20:00

   Sat, January 9               3 of 3 taken
     Taken      Iron 8:00 and 20:00, Zinc 12:00

   January 3 – 8                no doses recorded
```

**Out of scope**

- Sharing, printing or exporting the list. The two look at the phone together.
- Showing only missed doses, only one med, or several months at once.
- Remembering which of the two was open last.
- Statistics, and changing an old answer.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `dose-history`: the same history also as a list of days.

## Impact

- `androidApp`: the History screen with its state and processor, and the strings. What a day's entry says is worked out from the month that the screen already has.
- No change to the databases, the account, the reminders or the dependencies.
