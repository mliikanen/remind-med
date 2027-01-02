## MODIFIED Requirements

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

## ADDED Requirements

### Requirement: Each med shows when it was due
Wherever a due reminder lists its meds by name, each med SHALL show its own planned time, with the day if that isn't today.

#### Scenario: Meds of different reminders
- **WHEN** meds planned for 08:00 and 13:00 ring together at 15:00
- **THEN** the first shows 08:00 and the second 13:00

#### Scenario: From the day before
- **WHEN** a med planned for 22:00 yesterday rings this morning
- **THEN** it shows that it was due yesterday at 22:00
