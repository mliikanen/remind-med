## MODIFIED Requirements

### Requirement: Overlapping reminders ring as one
When a reminder comes due while an earlier one is unanswered, the system SHALL ring them as one reminder listing every unanswered med, except those held back by a med that is taken on its own (see `reminder-grouping`). During a snooze they SHALL ring when it ends (see `reminder-snooze`).

#### Scenario: Different meds
- **WHEN** a reminder for med B comes due while med A from an earlier reminder is unanswered
- **THEN** one alarm rings and asks for both A and B

#### Scenario: A med taken on its own comes due
- **WHEN** a med that is taken on its own comes due while med A from an earlier reminder is unanswered
- **THEN** the alarm asks only for the med taken on its own, and for A after the wait
