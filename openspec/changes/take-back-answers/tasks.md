# Tasks

## 1. Rules

- [ ] 1.1 Let an unanswered dose have the time at which it was taken back, and keep that time when it becomes missed. Verify with unit tests of `Dose`: older answer, later answer, same time, missed
- [ ] 1.2 Add `ReminderRules.takeBack`: when it is refused, the pause when idle, and joining a reminder that rings, is paused or is snoozed without changing its times. Verify with unit tests of each scenario
- [ ] 1.3 Test the waits after a med taken on its own: taken back, changed to skipped, changed to taken
- [ ] 1.4 Take in what was taken back elsewhere: known, unknown, and too late. Verify with unit tests

## 2. Storing and sharing

- [ ] 2.1 Save, load and send such a dose, and send it at sign-in. Verify with tests of the store and of two phones with the scripted account, in both orders of arrival
- [ ] 2.2 Test that its document is readable by the present format: status by name, time and zone
- [ ] 2.3 Show a time on Today and in the history only for taken and skipped doses. Verify with a unit test

## 3. Today

- [ ] 3.1 Add `Reminders.takeBack`, and the state and intents of the dialog to `TodayProcessor`. Verify with unit tests that run without Android: open, pick, save, cancel, not offered, and the dose leaving the list
- [ ] 3.2 Show the pencil and the dialog, with test tags, previews in light and dark and at large text, and descriptions for TalkBack. Verify with pictures
- [ ] 3.3 Test on the real screens: skipped to taken, taken back and ringing after 5 minutes, and after a restart of the app

## 4. Finish

- [ ] 4.1 Run one Maestro flow on the emulator: answer, take back, and the alarm returns over the lock screen
- [ ] 4.2 Run the full local gate, and add pictures and release notes to the pull request
