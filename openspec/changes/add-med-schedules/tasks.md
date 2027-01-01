# Tasks

## 1. Schedule rules

- [ ] 1.1 Model meds' schedules and compute the planned times of a date for all four kinds, start and end dates; verify with a unit test per `med-schedules` scenario, including month ends, leap days and daylight saving
- [ ] 1.2 Add pausing and resuming, and `effectiveFrom` with moved times; verify with unit tests for the pause, "earlier today" and "moved time" scenarios, and a clock set ahead and back
- [ ] 1.3 Compute the next planned time for any schedule; verify against a minute-by-minute search over generated schedules

## 2. Grouping and waiting rules

- [ ] 2.1 Group a day's doses and give each its ring time; verify with unit tests per grouping scenario, including exactly 30 minutes and midnight
- [ ] 2.2 Replace `planned` in `reconcile` with schedules; verify that all existing rule tests pass on the new input, and that 20 meds over 31 days take less than 50 ms
- [ ] 2.3 Hold doses back for a med taken on its own; verify with unit tests per waiting scenario, including snooze, skip, missed, restart, two at once and a clock moved back

## 3. Storage

- [ ] 3.1 Add schedules to `alarm.db` and amounts per time to `med.db`, with migrations; verify by migrating databases made with the released schema, and that `alarm.db` still contains no names or amounts
- [ ] 3.2 Load only recent doses and write only changes; verify with tests that old rows are kept and not rewritten
- [ ] 3.3 Save, pause and delete meds across both stores through the engine; verify with tests that stop between every two steps, and that details of earlier doses don't change

## 4. Test controls

- [ ] 4.1 Create real one-day meds from `reminders`, with arguments for the grouping window and the wait; remove the sample reminder and its button; verify that all existing Maestro areas pass

## 5. Meds

- [ ] 5.1 Add navigation with Today and Meds; verify with a Maestro flow that switches between them and goes back
- [ ] 5.2 Add the list of meds with the schedule in words, the next dose, and paused and ended states; verify the wording with unit tests
- [ ] 5.3 Add the form's draft and validation; verify with unit tests, including copying the previous amount and what is missing
- [ ] 5.4 Add the form with pickers and the question about unsaved edits; verify with Maestro flows in `maestro/run.sh meds` for adding a daily med, a cycle and editing a time
- [ ] 5.5 Add pausing, resuming and deleting; verify with Maestro flows, including pausing a med while it rings

## 6. Grouping on screen

- [ ] 6.1 Show the proposed grouping and "Take on its own" in the form; verify with a Maestro flow in `maestro/run.sh grouping` that the proposal matches what rings
- [ ] 6.2 Show waiting meds on the ringing and home screens; verify with a Maestro flow where others ring after the wait
- [ ] 6.3 Extend `maestro/recovery/run.sh` with a restart during a wait and a restart before unlock with real schedules; verify that it passes

## 7. Today

- [ ] 7.1 Show the day's doses with their states, the active reminder first, the next reminder and the empty state; verify with unit tests for the states and a Maestro flow through a day's doses

## 8. Integration checks

- [ ] 8.1 Run all unit tests, `codeQuality`, spec validation and `maestro/run.sh --all`; verify that everything passes
- [ ] 8.2 Add part 3 to `docs/pixel-checklist.md`, to be done with the released app: updating from the previous version, real meds, grouping and the next alarm; verify that each check says what to do and what to expect

## Workflow follow-up

- Merge `main` in once `add-reliable-alarm-core` is archived there, before archiving this change.
- Do part 3 of `docs/pixel-checklist.md` after the release.
