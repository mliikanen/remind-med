# Tasks

## 1. The length of a snooze

- [x] 1.1 Keep a length instead of presses, with the limits of design decision 1. Verify with unit tests without Android: each length, too short and too long, a length after presses, a press after a length, the clock moved back, and during a call
- [x] 1.2 Save it, with a migration. Verify in `StoresTest`, also with a running snooze of the released version

## 2. The screens

- [x] 2.1 Add the intents and the state of the selector to both processors. Verify with unit tests of `RingingProcessor` and `TodayProcessor` without Android: one tap, opening silences, confirming, cancelling, and the reminder ringing again or being answered elsewhere while it is open
- [x] 2.2 Show the three buttons, **Other** and the selector. Verify with screen tests, also on a locked phone and after turning it, and with previews: many meds, large text, and the selector
- [x] 2.3 Show lengths in hours and minutes, such as "Snoozed 1 hour 30 minutes". Verify with unit tests

## 3. Whole change

- [x] 3.1 Update the Maestro flows that use the changed texts. No new flow: lower tests cover it
- [x] 3.2 Run the checks in `docs/change-workflow.md` and the Maestro areas `snooze` and `recovery`, and verify that they pass

## Workflow follow-up

- Release notes and the changed pictures in the pull request
- Archive as the last commit
