# Tasks

## 1. The record

- [ ] 1.1 Add the queries for the doses planned in a month and the first planned day, with their names as they were then. Verify with tests of the stores: month borders, a dose older than 33 days, a renamed med and a deleted one
- [ ] 1.2 Add the `History` repository, which reads again after an answer, an edit and old doses from another phone. Verify with unit tests, including a dose that turns from missed to taken in an earlier month
- [ ] 1.3 Work out a day's mark and its groups of doses. Verify with unit tests without Android for each scenario of "A month shows how each day went"

## 2. The screen

- [ ] 2.1 Add `HistoryProcessor` with the state, intents and side effects of the design. Verify with unit tests that run without Android: opening, other months, both ends of the record, choosing days, midnight, no records, and restored state. Measure a month out of 20,000 doses once, and write the time in the pull request
- [ ] 2.2 Add the calendar, the list of the chosen day and the texts for screen readers. Verify with screen tests, and with pictures of a month with every mark, light and dark, and with large text
- [ ] 2.3 Give skipped its own icon, also on Today. Verify with the changed pictures

## 3. Three main screens

- [ ] 3.1 Add History to the navigation bar, with the account button in its top bar. Verify with a screen test that goes through all three, turns the phone, and gets to Today with Back from each

## 4. Whole change

- [ ] 4.1 Add History to the README's list of features if it has one, and to `docs/pixel-checklist.md`. Verify that the links and steps match the app
- [ ] 4.2 Run the checks in `docs/change-workflow.md`, and verify that they pass

## Workflow follow-up

- Release notes and the pictures in the pull request
- Archive as the last commit
