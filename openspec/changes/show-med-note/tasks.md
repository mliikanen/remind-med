# Tasks

## 1. The notes of due meds

- [ ] 1.1 Give each due med its note, as it is saved now. Verify with unit tests: with and without a note, after changing it while the med is due, for a deleted med, and that the notification doesn't contain it
- [ ] 1.2 Add the open notes to the state of the ringing screen and Today, with opening by itself. Verify with unit tests without Android for each scenario of "The note of a due med can be read"
- [ ] 1.3 Ask for unlocking before a note on the ringing screen. Verify with unit tests without Android for each scenario of "Notes need an unlocked phone", and that an answer that waits is still recorded

## 2. The cards

- [ ] 2.1 Show the arrow and the note on the cards, with the texts for screen readers and the test tags. Verify with screen tests on both screens, also on a locked phone, and with pictures of an open note among three meds and of a med alone with a long note, light and dark

## 3. Whole change

- [ ] 3.1 Add the notes to `docs/pixel-checklist.md`, with a locked phone. Verify that the steps match the app
- [ ] 3.2 Run the checks in `docs/change-workflow.md`, and verify that they pass

## Workflow follow-up

- Release notes and the pictures in the pull request
