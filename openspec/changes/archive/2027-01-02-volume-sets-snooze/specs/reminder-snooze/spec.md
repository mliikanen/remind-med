## RENAMED Requirements

- FROM: `### Requirement: Presses add up`
- TO: `### Requirement: Further presses set the length`

## MODIFIED Requirements

### Requirement: The power button snoozes
While the ringing screen is showing, pressing the power button SHALL snooze the reminder for 10 minutes at once. If a snooze was just set with the volume keys, that one SHALL be kept.

#### Scenario: Power while ringing
- **WHEN** a reminder rings on a locked phone and the user presses the power button
- **THEN** the alarm stops, the screen stays off, and the reminder rings again 10 minutes later

#### Scenario: Power after volume presses
- **WHEN** the user presses volume up three times and then the power button
- **THEN** the reminder rings again 20 minutes after the third volume press

### Requirement: Further presses set the length
After the first press, each volume up press within 2 seconds of the previous press SHALL add 5 minutes to the snooze, and each volume down press SHALL take off 5 minutes. The snooze SHALL stay between 5 minutes and 4 hours, and SHALL be counted from the latest press. A press SHALL NOT bring the sound back or end the snooze.

#### Scenario: Three presses
- **WHEN** the user presses volume up three times, each within 2 seconds of the previous one
- **THEN** the reminder rings again 20 minutes after the third press

#### Scenario: Up and down
- **WHEN** the user presses volume up four times and then volume down once, each within 2 seconds of the previous one
- **THEN** the snooze is 20 minutes

#### Scenario: Shortest
- **WHEN** the user presses volume down five times in a row
- **THEN** the snooze is 5 minutes and the alarm stays silent

#### Scenario: Maximum reached
- **WHEN** the snooze is 4 hours and the user presses volume up
- **THEN** it stays 4 hours

#### Scenario: Length settled
- **WHEN** the user presses volume up once and doesn't press again within 2 seconds
- **THEN** the snooze of 10 minutes is settled and the ringing screen closes

### Requirement: The snooze is confirmed
The system SHALL confirm every counted press with a short vibration, and show prominently the total snooze, the time the reminder will ring again, and how long the next press still counts. A press that can't change the length because of a limit SHALL vibrate twice.

#### Scenario: Confirmation
- **WHEN** the user presses volume up twice at 20:00
- **THEN** the phone vibrates briefly for each press and the screen shows 15 minutes and 20:15

#### Scenario: At the limit
- **WHEN** the snooze is 5 minutes and the user presses volume down
- **THEN** the phone vibrates twice and the snooze stays 5 minutes
