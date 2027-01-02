# Proposal

## Why

An answer is recorded at once, and a wrong tap, such as "Skip" instead of "Taken", can't be taken back (#72). The history is then wrong, and a med that wasn't taken is never asked for again.

## What Changes

- On Today, an answered dose can be tapped. A dialog shows its answer, and offers the others: taken, skipped, or not yet.
- **Taken or skipped** replaces the answer, as if the user had chosen that now.
- **Not yet** makes the dose due again. The reminder stays quiet for 5 minutes, as the user is holding the phone, and then rings until it is answered.
- Other phones of the account follow. The most recent choice counts, as it does for answers.

Not in this change:

- An "Undo" on the alarm screen. It would help only in the first seconds, and not after the last med, when that screen closes.
- Correcting doses of earlier days, and marking a missed dose as taken.

## Capabilities

### New Capabilities
- `answer-correction`: changing or taking back the answer of a dose, and what the reminder does then

### Modified Capabilities
- `sync`: a taken-back answer is shared, and counts by its time like an answer

## Impact

- `reminder/` (rules), `store/` and `sync/` (an unanswered dose can have a time), `today/` and `ui/` (the dialog)
- No new dependency, and no change to the database or to the format in the account. Older versions of the app read a taken-back answer already.
