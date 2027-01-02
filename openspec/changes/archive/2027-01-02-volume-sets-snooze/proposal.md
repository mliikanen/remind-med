# Proposal

## Why

Each press of a volume button, up or down, adds 10 minutes to the snooze. There is no way to take a press back, and no length in between (#46).

## What Changes

- The first press of either volume button silences the alarm and sets 10 minutes, as now.
- Each further press changes that: **volume up** adds 5 minutes, **volume down** takes off 5. The shortest is 5 minutes and the longest 4 hours, as on the screen.
- The snooze starts counting 2 seconds after the last press. Until then the length can be changed, and after that the screen closes sooner than now.
- The power button stays as it is: 10 minutes at once, or the longer snooze that was just set.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `reminder-snooze`: what the volume buttons do and when the length is settled.

## Impact

- The rules, `RingingActivity` and the hint on the ringing screen in `androidApp`. Nothing new is saved.
- Builds on `snooze-for-longer`, which gives a snooze a length.
- Pressing three times now gives 20 minutes up, or 5 down, instead of 30. Testers need to know.
