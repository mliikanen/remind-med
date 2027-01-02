# Tasks

## 1. When highlights go away

- [x] 1.1 Add the intents `TurnTo` and `GotIt` to the med form, with unit tests in `FillInFromNoteTest` that run without Android: each kind of value loses only its own highlight, the draft and undo stay, filling in again doesn't bring back what the user turned to, `GotIt` clears everything and keeps the values, and the state is the same after being saved and restored
- [x] 1.2 Dispatch `TurnTo` from every highlighted element when it gets the focus or is pressed. Verify with screen tests for a clock time whose dialog is cancelled, the next field reached with the keyboard, a field that already had the focus, the number of days, the wait, and the last day, and that the same values are highlighted after the activity is recreated, also when one of them has the focus
- [x] 1.3 Add "Got it" to the card, beside "Undo". Verify with a screen test that the card and all highlights go and the values stay

## 2. How it looks

- [x] 2.1 Animate losing a highlight as in design decision 4. Verify with screen tests that stop the clock: halfway it is between the two looks, appearing is immediate, and typing right after the tap keeps the focus and every letter
- [x] 2.2 Look at it on the emulator in light, dark and grey, and with animations removed, and verify that it goes away at once then

## 3. Whole change

- [x] 3.1 Run the checks in `docs/change-workflow.md` and the Maestro areas `meds` and `notes`, and verify that they pass

## Workflow follow-up

- Add pictures of the card before and after, and of the fading, to the pull request, and release notes
- Archive as the last commit, after `highlight-filled-in-fields` is merged
