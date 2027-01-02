# Tasks

## 1. The warning

- [x] 1.1 Change the warning's text as in design decision 3, and verify that the screen test for it and `maestro/readiness/run.sh` find the new text and that "Fix" still leads to the setting
- [x] 1.2 Color and order the warnings as in design decision 3. Verify with a screen test that the warning about full-screen alarms comes after the one about notifications and has another color, and look at both on the emulator in light and dark

## 2. Ringing without full-screen alarms

- [x] 2.1 Add screen tests with full-screen alarms not allowed: a due reminder has an ongoing notification with the meds and a working snooze button, what it opens when tapped is the ringing screen, where volume presses snooze, and turning the screen off without the ringing screen neither snoozes nor ends the alarm
- [x] 2.2 Add a case to `maestro/readiness/run.sh` for a phone locked with a PIN: it sounds, a volume key doesn't silence it, tapping the notification opens the ringing screen without unlocking, and a volume key snoozes there. Verify that the area passes, and that the PIN and the permission are as before afterwards, also when it fails
- [x] 2.3 Add a check to `docs/pixel-checklist.md` for a locked Pixel without full-screen alarms

## 3. Whole change

- [x] 3.1 Run the checks in `docs/change-workflow.md` and the Maestro areas `readiness`, `alarm` and `snooze`, and verify that they pass

## Workflow follow-up

- Add pictures of the warning before and after, and of the notification on the lock screen, to the pull request, and release notes
- Archive as the last commit
