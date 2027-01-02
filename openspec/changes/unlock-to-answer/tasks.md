# Tasks

## 1. Answers wait for unlocking

- [x] 1.1 Add `PhoneLock`, `pending`, the intents and `AskToUnlock` as in design decision 1, with unit tests in `RingingProcessorTest` that run without Android: an unlocked phone records at once and asks nothing, a locked one records nothing and asks, `Unlocked` records the pending answer once, `Unlocked` on a phone that is still locked records nothing, `UnlockCancelled` forgets it, and snoozing never asks
- [x] 1.2 Ask Android to unlock in `RingingActivity`, and keep it open while an answer is pending. Verify with screen tests for a locked phone that is unlocked, one where it is cancelled, and a reminder that pauses meanwhile

## 2. On the emulator, with a PIN

- [x] 2.1 Let `reboot` in `maestro/device.sh` wait for a new boot ID. Verify that `maestro/recovery/run.sh` passes
- [x] 2.2 Extend `restart_locked` in `maestro/recovery/run.sh`: "Take all" before the first unlock doesn't end the alarm until the PIN is entered. Verify that it passes
- [x] 2.3 Extend the locked case in `maestro/readiness/run.sh`: "Taken" and then back records nothing and the alarm goes on, and "Taken" and the PIN records it. Verify that it passes
- [x] 2.4 Describe in `docs/test-strategy.md` how to test with a PIN, and add checks for fingerprint and face to `docs/pixel-checklist.md`

## 3. Whole change

- [x] 3.1 Run the checks in `docs/change-workflow.md` and the Maestro areas `alarm`, `snooze`, `readiness` and `recovery`, and verify that they pass

## Workflow follow-up

- Release notes in the pull request. The screens look the same, so there are no pictures
- Archive as the last commit
