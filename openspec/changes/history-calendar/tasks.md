# Tasks

## 1. The time zone of an answer

- [ ] 1.1 Save the time zone with each answer, with the migration. Verify with unit tests without Android that it is the answering phone's and that `answeredAt` alone still decides between answers, and with the migration test that old answers are kept, with the value empty
- [ ] 1.2 Send it to the account and read it from there. Verify with tests of the documents, with and without the field and with an unknown name, and with `scripts/test-firestore.sh`

## 2. The record

- [ ] 2.1 Add the queries for the doses planned in a month and the first planned day, with their names as they were then. Verify with tests of the stores: month borders, a dose older than 33 days, a renamed med and a deleted one
- [ ] 2.2 Add the `History` repository, which reads again after an answer, an edit and old doses from another phone. Verify with unit tests, including a dose that turns from missed to taken in an earlier month
- [ ] 2.3 Work out how much of a day is taken, and add the coming days of this month from the plan. Verify with unit tests without Android for each scenario of "A month shows how much of each day was taken"

## 3. The screen

- [ ] 3.1 Add `HistoryProcessor` with the state, intents and side effects of the design. Verify with unit tests that run without Android: opening, other months, both ends of the record, choosing days, midnight, no records, and restored state. Measure a month out of 20,000 doses once, and write the time in the pull request
- [ ] 3.2 Add the calendar, the list of the chosen day and the texts for screen readers. Verify with screen tests, also with weeks that start on Sunday, and with pictures of a month with every kind of day, light and dark, and with large text

## 4. Three main screens

- [ ] 4.1 Add History to the navigation bar, with the account button in its top bar. Verify with a screen test that goes through all three, turns the phone, and gets to Today with Back from each

## 5. Whole change

- [ ] 5.1 Add History to the README's list of features if it has one, and to `docs/pixel-checklist.md`. Verify that the links and steps match the app
- [ ] 5.2 Run the checks in `docs/change-workflow.md`, and verify that they pass

## Workflow follow-up

- Release notes and the pictures in the pull request
- Archive as the last commit
