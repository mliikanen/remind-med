## RENAMED Requirements

- FROM: `### Requirement: Only the most recent unhandled reminder rings`
- TO: `### Requirement: Recent unhandled reminders ring together`

## MODIFIED Requirements

### Requirement: Recent unhandled reminders ring together
After the app could not run, or a call kept reminders quiet, the system SHALL ring for the most recent unhandled reminder however old it is, and together with it for every other unhandled one that came due within the last 12 hours. It SHALL NOT matter whether a reminder had already rung before. Each med SHALL be asked for only once, for its latest dose.

#### Scenario: Three reminders missed
- **WHEN** reminders for different meds at 08:00, 13:00 and 20:00 came due while the phone was off, and it is turned on at 21:30
- **THEN** one alarm rings with the meds of 13:00 and 20:00

#### Scenario: Off for days
- **WHEN** the phone was off for three days and its most recent reminder came due 20 hours ago
- **THEN** only that reminder rings

#### Scenario: Same med twice
- **WHEN** a med was planned for 13:00 and 20:00 while the phone was off, and it is turned on at 21:30
- **THEN** the alarm asks once for it, for 20:00, and the dose of 13:00 is recorded as missed

#### Scenario: Rang before the phone was turned off
- **WHEN** reminders for different meds at 08:00 and 13:00 rang and were not answered, the phone was then turned off, and it is turned on at 21:30 with nothing newer due
- **THEN** it rings for the meds of 13:00, and the doses of 08:00 are recorded as missed

#### Scenario: Rang before a call
- **WHEN** a reminder from 08:00 is still unanswered, one for another med comes due at 20:30 during a call, and the call ends at 20:40
- **THEN** it rings for the meds of 20:30, and the doses of 08:00 are recorded as missed

#### Scenario: Snoozed before the phone was turned off
- **WHEN** a reminder was snoozed, its snooze ended while the phone was off, and no later reminder came due
- **THEN** it rings after the restart

### Requirement: Older unhandled reminders become missed
The system SHALL record the other unanswered doses from before the last 12 hours as missed and SHALL NOT ring for them again. The ringing screen SHALL mention how many earlier reminders had doses that became missed.

#### Scenario: Older reminders
- **WHEN** the phone is turned on at 21:30, and reminders for different meds at 08:00, 13:00 and 20:00 were unhandled
- **THEN** the doses of 08:00 are recorded as missed and the screen says that 1 earlier reminder was missed

#### Scenario: Nothing older
- **WHEN** all unhandled reminders came due within the last 12 hours and have different meds
- **THEN** nothing is recorded as missed

### Requirement: Reminders follow local time
After a change of time zone or clock, the system SHALL reschedule upcoming reminders to their planned local times. A dose already answered SHALL NOT be asked for again.

#### Scenario: Time zone change
- **WHEN** a reminder is planned for 20:00 and the phone moves to another time zone before it is due
- **THEN** it rings at 20:00 in the new time zone

#### Scenario: Travel skips planned times
- **WHEN** reminders are planned for 20:00 and 21:00 and the phone moves to a time zone where it is already past both
- **THEN** one alarm rings at once with the meds of both

#### Scenario: Travel repeats a planned time
- **WHEN** the 20:00 dose was answered and the phone moves to a time zone where it is not yet 20:00
- **THEN** that dose doesn't ring again

#### Scenario: Clock moved back
- **WHEN** the 20:00 dose was answered and the clock is moved back to 19:30
- **THEN** that dose doesn't ring at 20:00 again
