# Tasks

## 1. The rules

- [x] 1.1 Keep the snoozed doses, and hold back what comes due. Verify with unit tests without Android: another med, several, the next dose of the same med, all snoozed meds answered early, the 12-hour rule at the end, during a call, and the phone off during the snooze
- [x] 1.2 Verify the same way a med taken on its own: snoozed itself, or coming due meanwhile, and then answered during or after the snooze
- [x] 1.3 Save the doses, with a migration. Verify in `StoresTest`, also with a running snooze of the released version

## 2. What the app shows

- [x] 2.1 Show until when the others wait. Verify with a unit test, and with one of `TodayProcessor` that a med which comes due during a snooze is shown and can be answered

## 3. Whole change

- [x] 3.1 Run the checks in `docs/change-workflow.md` and the Maestro area `snooze`, and verify that they pass

## Workflow follow-up

- Release notes in the pull request
- Archive as the last commit
