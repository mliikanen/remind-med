# Proposal

## Why

Another med that comes due ends a snooze early: the alarm rings again for everything, however long the user asked for quiet. With snoozes of up to 4 hours (#44) that would happen often.

## What Changes

- A snooze is one quiet period. Meds that come due meanwhile wait for its end, and everything rings together then.
- A med taken on its own that is among them rings first, and the others after its wait.
- The app shows the waiting meds as due at once, so they can be answered early.
- Once every snoozed med is answered, what came due meanwhile rings at once.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `reminder-snooze`: a snooze holds back what comes due.
- `reminder-alarm`: reminders that overlap with a snooze.
- `reminder-grouping`: a med taken on its own that comes due during a snooze.

## Impact

- The rules, and the saved state with a migration.
- Meds can now ring late because of a snooze of other meds: up to 60 minutes as snoozes are today, and up to 4 hours with #44.
