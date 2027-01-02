# reminder-alarm Specification

## Purpose

Makes a due medication reminder impossible to overlook: it rings on time, returns until every med in it is answered, and records each answer.

## Requirements

### Requirement: A due reminder rings on time
The system SHALL start ringing within 3 minutes of a reminder's due time, never before it. The due time is that of its earliest dose, or the end of the wait if it is held back by a med taken on its own (see `reminder-grouping`). It SHALL ring with alarm sound and vibration, without a network connection and whether or not the app is open. During a call it waits (see `reminder-calls`).

#### Scenario: Phone is idle
- **WHEN** a reminder comes due while the phone is locked, idle and offline
- **THEN** it starts ringing within 3 minutes of the due time

#### Scenario: App is not running
- **WHEN** a reminder comes due after the app was swiped away from recent apps
- **THEN** it rings as usual

#### Scenario: Grouped doses
- **WHEN** a reminder has doses planned for 08:00 and 08:20
- **THEN** it starts ringing at 08:00 and not again at 08:20

### Requirement: The alarm takes over a locked phone
On a locked phone where full-screen alarms are allowed, the system SHALL turn the screen on and show the ringing reminder over the lock screen, where it can be snoozed without unlocking.

#### Scenario: Screen is off
- **WHEN** a reminder starts ringing while the phone is locked with its screen off
- **THEN** the screen turns on and shows the due time, the meds and the ways to answer or snooze

### Requirement: The alarm is reachable on an unlocked phone
On an unlocked phone in use, the system SHALL show a ringing reminder as a notification that stays on screen, offers snooze, and opens the ringing screen when tapped.

#### Scenario: Another app is open
- **WHEN** a reminder starts ringing while another app is in use
- **THEN** the alarm sounds and its notification stays on screen with a snooze action

### Requirement: Each med is answered separately
The system SHALL let the user mark each med in a reminder as taken or skipped. An answered med SHALL no longer be listed in the reminder. While more than one med is unanswered, the system SHALL offer one action that marks all of them as taken, and another, less prominent, that marks all of them as skipped. Both SHALL answer only the meds that were listed when the user chose it.

#### Scenario: Take all
- **WHEN** the user chooses to take all in a reminder with two unanswered meds
- **THEN** both are recorded as taken and the reminder ends

#### Scenario: Skip all
- **WHEN** the user chooses to skip all in a reminder with two unanswered meds
- **THEN** both are recorded as skipped and the reminder ends

#### Scenario: Mixed answers
- **WHEN** the user marks one med as taken and the other as skipped
- **THEN** each answer is recorded for its own med and the reminder ends

#### Scenario: The rest in one go
- **WHEN** a reminder has Iron, Magnesium and Zinc, and the user skips Iron and then chooses to take all
- **THEN** Iron is no longer listed after it is skipped, it stays recorded as skipped, and Magnesium and Zinc are recorded as taken

#### Scenario: One left
- **WHEN** a reminder has two meds and the user answers one of them
- **THEN** the other has its own answers, and there is no action for all

### Requirement: Only answers end a reminder
A reminder SHALL end only when every med in it is taken, skipped or missed. Leaving the ringing screen, or the screen turning off, SHALL NOT end it.

#### Scenario: Screen times out
- **WHEN** a reminder rings while another app is in use and the screen turns off by itself
- **THEN** the alarm continues, and the ringing screen is shown within 5 seconds if full-screen alarms are allowed

#### Scenario: Notification dismissed
- **WHEN** the user swipes away the notification of an unanswered reminder
- **THEN** the reminder stays active and rings again as planned

### Requirement: An unanswered reminder returns
A reminder that is neither answered nor snoozed SHALL ring for 5 minutes, pause for 5 minutes and ring again, repeating until it ends.

#### Scenario: Nobody reacts
- **WHEN** a reminder has rung for 5 minutes without a reaction
- **THEN** it goes quiet, and rings again 5 minutes later

#### Scenario: Partly answered
- **WHEN** one of two meds is answered and the reminder later rings again
- **THEN** only the unanswered med is asked for

### Requirement: Overlapping reminders ring as one
When a reminder comes due while an earlier one is unanswered, the system SHALL ring them as one reminder listing every unanswered med, except those held back by a med that is taken on its own (see `reminder-grouping`). During a snooze they SHALL ring when it ends (see `reminder-snooze`).

#### Scenario: Different meds
- **WHEN** a reminder for med B comes due while med A from an earlier reminder is unanswered
- **THEN** one alarm rings and asks for both A and B

#### Scenario: A med taken on its own comes due
- **WHEN** a med that is taken on its own comes due while med A from an earlier reminder is unanswered
- **THEN** the alarm asks only for the med taken on its own, and for A after the wait

### Requirement: An earlier dose gives way to the next dose of the same med
When a dose comes due while an earlier dose of the same med is unanswered, the system SHALL record the earlier dose as missed and ask only for the new one.

#### Scenario: Same med comes due again
- **WHEN** the evening dose of med A comes due while its morning dose is unanswered
- **THEN** the morning dose is recorded as missed and the alarm asks for one dose of A

### Requirement: An answer given elsewhere stops the alarm
The system SHALL stop a ringing or snoozed reminder as soon as its last unanswered med is answered anywhere, not only on the ringing screen.

#### Scenario: Answered in the app
- **WHEN** a reminder is ringing and its last unanswered med is marked as taken on the app's home screen
- **THEN** the sound, vibration, notification and ringing screen end

### Requirement: Answers are recorded with their context
For each dose the system SHALL keep the med's name and dose as they were when it came due, the planned time, the answer and the time of the answer.

#### Scenario: Answer after a delay
- **WHEN** a dose planned for 20:00 is marked as taken at 20:25
- **THEN** the record shows taken, planned 20:00 and answered 20:25

### Requirement: Med details stay hidden before the first unlock
After a restart and before the phone is first unlocked, the system SHALL ring without showing med names or doses, and SHALL offer answers for the whole reminder, which need unlocking like any other.

#### Scenario: Ringing before first unlock
- **WHEN** a reminder with two meds rings after a restart, before the first unlock
- **THEN** the screen shows "2 meds due" without names and offers to take all, skip all or snooze

#### Scenario: Answered before first unlock
- **WHEN** the user chooses to take all there and unlocks the phone
- **THEN** both meds are recorded as taken

### Requirement: Without full-screen alarms the notification is the alarm
Where full-screen alarms are not allowed, a reminder SHALL ring with the same sound and vibration, shown as a notification that is readable on the lock screen and offers snooze there. Tapping it SHALL open the ringing screen, without unlocking the phone.

#### Scenario: Locked phone
- **WHEN** a reminder rings on a locked phone without full-screen alarms, and the user turns the screen on
- **THEN** the lock screen shows the notification with the meds, and it can be snoozed there without unlocking

#### Scenario: Opened from the lock screen
- **WHEN** the user taps that notification
- **THEN** the ringing screen opens over the lock screen, with the ways to answer, and the volume and power buttons snooze

### Requirement: Answering needs an unlocked phone
On a locked phone the system SHALL ask the user to unlock it when they choose an answer, and record the answer only once it is unlocked, without asking for it again. The alarm SHALL go on ringing meanwhile. Snoozing SHALL NOT need unlocking. A phone without a PIN or other secure lock SHALL take answers at once.

#### Scenario: Unlocked to answer
- **WHEN** a reminder rings on a locked phone, and the user marks a med as taken and then unlocks the phone
- **THEN** the med is recorded as taken

#### Scenario: Unlocking cancelled
- **WHEN** the user marks a med as taken on a locked phone and doesn't unlock it
- **THEN** nothing is recorded, and the alarm goes on

#### Scenario: Ringing ends meanwhile
- **WHEN** the reminder goes quiet by itself while the phone asks to be unlocked, and the user then unlocks it
- **THEN** the answer is recorded

#### Scenario: Looks change meanwhile
- **WHEN** the phone switches to its dark theme, or the screen turns, while the phone asks to be unlocked, and the user then unlocks it
- **THEN** the answer is recorded

#### Scenario: Already unlocked
- **WHEN** the user answers on an unlocked phone
- **THEN** the answer is recorded at once

### Requirement: Each med shows when it was due
Wherever a due reminder lists its meds by name, each med SHALL show its own planned time, with the day if that isn't today.

#### Scenario: Meds of different reminders
- **WHEN** meds planned for 08:00 and 13:00 ring together at 15:00
- **THEN** the first shows 08:00 and the second 13:00

#### Scenario: From the day before
- **WHEN** a med planned for 22:00 yesterday rings this morning
- **THEN** it shows that it was due yesterday at 22:00

### Requirement: Answers and snoozes stay in view
However many meds a ringing reminder has, the ringing screen SHALL keep in view the action that answers them all and the ways to snooze, and let the user scroll the meds behind them. It SHALL be visible that the meds go on behind those actions. This SHALL hold also with the largest text size of the phone, in upright position.

#### Scenario: Many meds
- **WHEN** a reminder rings with six meds
- **THEN** take all and every way to snooze are in view without scrolling, and each med can be scrolled into view and answered

#### Scenario: A snooze is being set
- **WHEN** the user snoozes that reminder with the volume buttons
- **THEN** the length of the snooze is shown, and take all and the ways to snooze stay where they were

#### Scenario: Large text
- **WHEN** a reminder with two meds rings on a phone with the largest text size
- **THEN** take all and every way to snooze are in view, and both meds can be scrolled into view and answered

### Requirement: The note of a due med can be read
Wherever a due reminder lists its meds by name, the system SHALL show which of them have a note, and let the user show and hide the whole note, as it is saved now. Showing or hiding it SHALL NOT answer the med or end the alarm. A note SHALL NOT be shown before the user asks for it. A note of nothing but spaces and line breaks SHALL count as none.

#### Scenario: One of several
- **WHEN** Iron and Magnesium are due, only Magnesium has a note, and the user taps Magnesium
- **THEN** its note is shown with its line breaks, both meds are still unanswered, and Iron offers no note

#### Scenario: Empty note
- **WHEN** a med is due whose note is a single line break
- **THEN** nothing on its card says that it has a note

#### Scenario: The others are answered
- **WHEN** two meds with notes are due, both notes are hidden, and the user answers one of the meds
- **THEN** the note of the other stays hidden

### Requirement: Notes need an unlocked phone
On a locked phone the system SHALL show that a med has a note, but SHALL ask the user to unlock the phone before it shows the note, and then show it without being asked again. The alarm SHALL go on meanwhile. A phone without a PIN or other secure lock SHALL show it at once. No notification SHALL contain a note.

#### Scenario: Unlocked to read
- **WHEN** a reminder rings on a locked phone, and the user taps a med that has a note and unlocks the phone
- **THEN** the note is shown, nothing is answered, and the alarm goes on

#### Scenario: Unlocking cancelled
- **WHEN** the user taps the med but doesn't unlock the phone
- **THEN** the note stays hidden

#### Scenario: Locked again
- **WHEN** a note is shown on the ringing screen, and the phone is locked and its screen turned on again
- **THEN** the note is hidden

### Requirement: All meds are answered only by holding
With touch, the actions that answer all meds SHALL have to be held for a moment, and SHALL show how much of it is left. Letting go or sliding off earlier SHALL answer nothing. Without touch, such as with a screen reader, a switch or a keyboard, they SHALL work without holding.

#### Scenario: Held
- **WHEN** the user holds the action that takes all until it is full
- **THEN** all the listed meds are recorded as taken, without waiting for the finger to be lifted

#### Scenario: Tapped
- **WHEN** the user only taps the action that takes or skips all
- **THEN** nothing is answered, and the alarm goes on

#### Scenario: Held again
- **WHEN** the user lets go when the action is half full, and holds it again a moment later
- **THEN** it goes on from what was left, which has become less meanwhile

#### Scenario: Slid off
- **WHEN** the finger slides off the action before it is full
- **THEN** nothing is answered

#### Scenario: Locked phone
- **WHEN** the user holds the action on a locked phone until it is full
- **THEN** the phone asks to be unlocked, and the meds are answered once it is

#### Scenario: The meds change meanwhile
- **WHEN** a med joins the reminder, or is answered on another phone, while the action is held
- **THEN** nothing is answered until the action has been held for the full time again

#### Scenario: Screen reader
- **WHEN** the user double-taps the action that takes all with a screen reader, in a reminder with three meds
- **THEN** the three are answered at once, and the screen reader has said beforehand what the double tap does

#### Scenario: Animations turned off
- **WHEN** animations are turned off in the phone's settings
- **THEN** the action has to be held just as long
