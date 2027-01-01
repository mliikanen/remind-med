# Spec Delta

## MODIFIED Requirements

### Requirement: A due reminder rings on time
The system SHALL start ringing within 3 minutes of a reminder's due time, never before it. The due time is that of its earliest dose, or the end of the wait if it is held back by a med taken on its own (see `reminder-grouping`). It SHALL ring with alarm sound and vibration, without a network connection and whether or not the app is open.

#### Scenario: Phone is idle
- **WHEN** a reminder comes due while the phone is locked, idle and offline
- **THEN** it starts ringing within 3 minutes of the due time

#### Scenario: App is not running
- **WHEN** a reminder comes due after the app was swiped away from recent apps
- **THEN** it rings as usual

#### Scenario: Grouped doses
- **WHEN** a reminder has doses planned for 08:00 and 08:20
- **THEN** it starts ringing at 08:00 and not again at 08:20

### Requirement: Overlapping reminders ring as one
When a reminder comes due while an earlier one is unanswered, the system SHALL ring them as one reminder listing every unanswered med, except those held back by a med that is taken on its own (see `reminder-grouping`).

#### Scenario: Different meds
- **WHEN** a reminder for med B comes due while med A from an earlier reminder is unanswered
- **THEN** one alarm rings and asks for both A and B

#### Scenario: A med taken on its own comes due
- **WHEN** a med that is taken on its own comes due while med A from an earlier reminder is unanswered
- **THEN** the alarm asks only for the med taken on its own, and for A after the wait
