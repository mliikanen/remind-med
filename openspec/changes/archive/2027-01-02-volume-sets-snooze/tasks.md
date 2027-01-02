# Tasks

## 1. The rules

- [x] 1.1 Make the first press 10 minutes and the later ones 5 more or less, with the limits and the 2 seconds of the design. Verify with unit tests without Android: up, down, mixed, both limits, a late press, a press after a length chosen on the screen, and the power button after them

## 2. The ringing screen

- [x] 2.1 Tell up from down, and close 2 seconds after the last press. Verify with unit tests of `RingingProcessor` without Android, and screen tests with real key events, also during a call and with a held key
- [x] 2.2 Vibrate twice at a limit, and change the hint. Verify with a screen test and the pictures

## 3. Whole change

- [x] 3.1 Update the Maestro flow `snooze/volume-key` if its texts change, and the checks of the volume buttons in `docs/pixel-checklist.md`
- [x] 3.2 Run the checks in `docs/change-workflow.md` and the Maestro area `snooze`, and verify that they pass

## Workflow follow-up

- Release notes and the changed pictures in the pull request
- Archive as the last commit
