# Proposal

## Why

The ringing screen shows over the lock screen with every answer on it, so anyone who holds the phone can mark a med as taken or skipped. Only someone who can unlock the phone should be able to. Snoozing is harmless, as the reminder comes back.

## What Changes

- On a locked phone, tapping an answer asks to unlock the phone first, by fingerprint, face or PIN. The answer is recorded as soon as that succeeds, without another tap.
- If unlocking is cancelled, nothing is recorded, and the ringing screen is back as it was. The alarm goes on ringing all the while.
- Snoozing works without unlocking, as now: with the volume and power buttons, on the ringing screen and in the notification.
- This applies also after a restart, before the phone is first unlocked. "Take all" and "Skip all" ask to unlock there too.
- A phone without a PIN or other secure lock, or one that Android keeps unlocked, such as with Extend Unlock, takes answers as now.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `reminder-alarm`: answering needs an unlocked phone. What can be done over the lock screen, and before the first unlock, changes with it.

## Impact

- The ringing screen in `androidApp`: its contract, processor and activity. The home screen stays as it is, as Android shows it only on an unlocked phone. So do the rules, and what is saved.
- The unit and screen tests, and the scripts in `maestro/recovery` and `maestro/readiness`, where the emulator has a PIN. The Maestro flows run without a lock and stay as they are.
