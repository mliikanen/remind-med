# Proposal

## Why

Snoozing for longer than 10 minutes takes several presses of a volume button within seconds, or several rounds of the alarm (#44). When the meds are at home and the user isn't, they know right away that it will take an hour or more.

## What Changes

- The ringing screen and Today offer 10 minutes, 30 minutes and 1 hour with one tap.
- **Other** opens a selector for any other length, in hours and minutes, from 5 minutes to 4 hours.
- Opening the selector already silences the alarm with a snooze of 10 minutes, so that choosing isn't done under the noise and the reminder returns even if nothing is chosen.
- None of this needs unlocking, as now.
- The notification keeps its one button for 10 minutes. Tapping the notification leads to the other lengths.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `reminder-snooze`: the lengths that the screens offer, the selector, and the longest snooze.

## Impact

- The rules, the saved state with a migration, and the two screens in `androidApp`.
- The volume and power buttons stay as they are. The volume buttons change in #46, which builds on this.
- Builds on `snooze-holds-back`: meds can now ring up to 4 hours late because of a snooze of other meds.
