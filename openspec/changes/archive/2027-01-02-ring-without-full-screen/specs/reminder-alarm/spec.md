# reminder-alarm Delta

## MODIFIED Requirements

### Requirement: The alarm takes over a locked phone
On a locked phone where full-screen alarms are allowed, the system SHALL turn the screen on and show the ringing reminder over the lock screen, usable without unlocking.

#### Scenario: Screen is off
- **WHEN** a reminder starts ringing while the phone is locked with its screen off
- **THEN** the screen turns on and shows the due time, the meds and the ways to answer or snooze

### Requirement: Only answers end a reminder
A reminder SHALL end only when every med in it is taken, skipped or missed. Leaving the ringing screen, or the screen turning off, SHALL NOT end it.

#### Scenario: Screen times out
- **WHEN** a reminder rings while another app is in use and the screen turns off by itself
- **THEN** the alarm continues, and the ringing screen is shown within 5 seconds if full-screen alarms are allowed

#### Scenario: Notification dismissed
- **WHEN** the user swipes away the notification of an unanswered reminder
- **THEN** the reminder stays active and rings again as planned

## ADDED Requirements

### Requirement: Without full-screen alarms the notification is the alarm
Where full-screen alarms are not allowed, a reminder SHALL ring with the same sound and vibration, shown as a notification that is readable on the lock screen and offers snooze there. Tapping it SHALL open the ringing screen, without unlocking the phone.

#### Scenario: Locked phone
- **WHEN** a reminder rings on a locked phone without full-screen alarms, and the user turns the screen on
- **THEN** the lock screen shows the notification with the meds, and it can be snoozed there without unlocking

#### Scenario: Opened from the lock screen
- **WHEN** the user taps that notification
- **THEN** the ringing screen opens over the lock screen, where the meds can be answered and the volume and power buttons snooze
