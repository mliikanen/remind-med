# reminder-alarm Delta

## ADDED Requirements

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

## MODIFIED Requirements

### Requirement: The alarm takes over a locked phone
On a locked phone where full-screen alarms are allowed, the system SHALL turn the screen on and show the ringing reminder over the lock screen, where it can be snoozed without unlocking.

#### Scenario: Screen is off
- **WHEN** a reminder starts ringing while the phone is locked with its screen off
- **THEN** the screen turns on and shows the due time, the meds and the ways to answer or snooze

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
