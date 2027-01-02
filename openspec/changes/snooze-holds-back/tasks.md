# Tasks

## 1. The rules

- [ ] 1.1 Keep the snoozed doses, and hold back what comes due. Verify with unit tests without Android: another med, several, the next dose of the same med, all snoozed meds answered early, the 12-hour rule at the end, during a call, and the phone off during the snooze
- [ ] 1.2 Verify the same way a med taken on its own: snoozed itself, or coming due meanwhile, and then answered during or after the snooze
- [ ] 1.3 Save the doses, with a migration. Verify in `StoresTest`, also with a running snooze of the released version

## 2. What the app shows

- [ ] 2.1 Show until when the others wait. Verify with a unit test, and with a screen test that a med which comes due during a snooze is shown and can be answered

## 3. Whole change

- [ ] 3.1 Run the checks in `docs/change-workflow.md` and the Maestro area `snooze`, and verify that they pass

## Workflow follow-up

- Release notes in the pull request
- Archive as the last commit
