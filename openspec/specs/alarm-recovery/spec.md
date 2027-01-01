# alarm-recovery Specification

## Purpose

Keeps reminders correct after the phone or the app was not running, without user action wherever Android allows it and without replaying a backlog of old alarms.

## Requirements

### Requirement: Alarms return without opening the app
After a phone restart, an app crash or an app update, the system SHALL restore all upcoming reminders and any unanswered one without the user opening the app.

#### Scenario: Restart
- **WHEN** the phone restarts and is not unlocked, and a reminder comes due afterwards
- **THEN** it rings on time

#### Scenario: App update
- **WHEN** the app is updated and not opened, and a reminder comes due afterwards
- **THEN** it rings on time

### Requirement: A crash doesn't end an alarm
If the app stops unexpectedly while a reminder is ringing, the reminder SHALL ring again within 2 minutes. If its 5 minutes of ringing end in the meantime, it SHALL pause and return as usual.

#### Scenario: Process killed while ringing
- **WHEN** the app's process is killed while a reminder is ringing
- **THEN** the same reminder rings again within 2 minutes with the answers given so far kept

### Requirement: Alarms return when the app is opened
Where Android prevents the app from running by itself, such as after a force stop, the system SHALL restore reminders as soon as the app is opened.

#### Scenario: Force stop
- **WHEN** the app was force stopped, a reminder came due, and the user opens the app
- **THEN** that reminder rings and upcoming reminders are scheduled

### Requirement: Only the most recent unhandled reminder rings
When several reminders came due while the app could not run, the system SHALL ring only the most recent one that is unhandled, with all its unanswered meds.

#### Scenario: Three reminders missed
- **WHEN** reminders at 08:00, 13:00 and 20:00 came due while the phone was off, and it is turned on at 21:30
- **THEN** one alarm rings, for the 20:00 reminder

#### Scenario: Snoozed before the phone was turned off
- **WHEN** a reminder was snoozed, its snooze ended while the phone was off, and no later reminder came due
- **THEN** it rings after the restart

### Requirement: Older unhandled reminders become missed
The system SHALL record the unanswered doses of older reminders as missed, SHALL NOT ring them again, and SHALL mention on the ringing screen how many reminders were missed.

#### Scenario: Older reminders
- **WHEN** the 20:00 reminder rings after a restart, and those of 08:00 and 13:00 were unhandled
- **THEN** their doses are recorded as missed and the screen says that 2 earlier reminders were missed

### Requirement: Recovery keeps a running snooze
Recovery SHALL NOT shorten, extend or end a snooze that is still running.

#### Scenario: Restart during a snooze
- **WHEN** a reminder is snoozed until 20:30 and the phone restarts at 20:10
- **THEN** it stays quiet until 20:30 and then rings

### Requirement: Recovery is repeatable
Running recovery any number of times SHALL have the same result as running it once: no duplicate alarms, and no change to recorded answers.

#### Scenario: App opened after a restart
- **WHEN** the phone restarts, a reminder rings and is answered, and the user then opens the app
- **THEN** it doesn't ring again and its answer is unchanged

### Requirement: Reminders follow local time
After a change of time zone or clock, the system SHALL reschedule upcoming reminders to their planned local times. A dose already answered SHALL NOT be asked for again.

#### Scenario: Time zone change
- **WHEN** a reminder is planned for 20:00 and the phone moves to another time zone before it is due
- **THEN** it rings at 20:00 in the new time zone

#### Scenario: Travel skips planned times
- **WHEN** reminders are planned for 20:00 and 21:00 and the phone moves to a time zone where it is already past both
- **THEN** the 21:00 reminder rings at once and the 20:00 one is recorded as missed

#### Scenario: Travel repeats a planned time
- **WHEN** the 20:00 dose was answered and the phone moves to a time zone where it is not yet 20:00
- **THEN** that dose doesn't ring again

#### Scenario: Clock moved back
- **WHEN** the 20:00 dose was answered and the clock is moved back to 19:30
- **THEN** that dose doesn't ring at 20:00 again
