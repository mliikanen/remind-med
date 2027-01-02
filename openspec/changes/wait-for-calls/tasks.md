# Tasks

## 1. After the phone was off

- [x] 1.1 Ring for the newest reminder and those of the last 12 hours as in design decision 4, and count the missed ones. Verify with `ReminderRulesTest` and `ScheduledRemindersTest`, without Android: different meds, the same med twice, off for days, exactly 12 hours, unanswered since before the phone was off, meds that wait for another, and travel
- [x] 1.2 Show on each med's card when it was due, with the day if it isn't today. Verify with a screen test, and with previews that compare the pictures

## 2. During a call

- [x] 2.1 Add `Phase.Held`, `heldSince` and the 2-hour limit to the rules as in design decisions 1 and 3. Verify with unit tests without Android: due during a call, answered call while ringing, snooze that ends in a call, snoozed and answered while held, two reminders, the limit, and a second reminder after the limit
- [x] 2.2 Save them, with a migration. Verify in `StoresTest`, also from the released version's database
- [x] 2.3 Add `isInCall` to `AlarmDevice`, and let `RingingService` stay quiet while held, follow the audio mode and wait 3 seconds after a call. Verify with Robolectric tests that change the audio mode
- [x] 2.4 Show on both screens that the reminder waits for the call, and let the volume buttons through. Verify with unit tests of `RingingProcessor` and `TodayProcessor`, screen tests and previews

## 3. On the emulator

- [x] 3.1 Add a script to the Maestro area `alarm` with the emulator's pretend phone calls: due during a call is silent and rings after it, and an answered call silences a ringing alarm. No lower test has a real call. Verify that it passes
- [ ] 3.2 Update the recovery script for what rings after a restart, and verify that `recovery` passes

## 4. Whole change

- [x] 4.1 Add checks to `docs/pixel-checklist.md`: a phone call, Google Meet, Teams, Slack and WhatsApp, each ended and followed by the alarm
- [ ] 4.2 Run the checks in `docs/change-workflow.md` and the Maestro areas `alarm`, `snooze` and `recovery`, and verify that they pass

## Workflow follow-up

- Release notes and the changed pictures in the pull request
- Archive as the last commit
