# Tasks

## 1. Which values are highlighted

- [x] 1.1 Add `Highlights` and the function that compares two drafts, with unit tests for each kind of value, a new med's default time, a blank amount, and a removed time
- [x] 1.2 Keep the highlights in `MedFormState`: add when filling in, remove on `Change`, return to the earlier ones on undo. Test in `FillInFromNoteTest`, without Android, every scenario of the first two requirements, and that the state is the same after being saved and restored

## 2. How they look

- [x] 2.1 Add the highlight's color, icon and text for screen readers, and use them for every value in design decision 3 and for the card. Verify that `codeQuality` passes, and look at a filled-in form on the emulator in light and dark, with a colorful wallpaper and a grey one
- [x] 2.2 Verify with a screen test that a highlighted time with a problem still shows the problem

## 3. Whole flow

- [x] 3.1 In the screen tests (`NotesScreensTest`), check by the text for screen readers that filled-in values are highlighted, that changing an amount removes only its highlight and keeps the focus in the field, and that undo removes them
- [x] 3.2 Run the checks in `docs/change-workflow.md` and the Maestro areas `meds` and `notes`, and verify that they pass

## Workflow follow-up

- Add release notes to the pull request
- Archive as the last commit, after `add-note-fill-in` is merged
