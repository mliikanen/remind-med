# today Specification

## Purpose

Shows at a glance what the user still has to take today and what is already done.

## Requirements

### Requirement: The day's doses are listed
The home screen SHALL list today's doses by time with name, amount and state: upcoming, due, taken, skipped or missed. Doses that ring together SHALL be shown together.

#### Scenario: Middle of the day
- **WHEN** the morning dose was taken and an evening dose is planned
- **THEN** the screen shows the morning dose as taken and the evening dose as upcoming with its time

### Requirement: The active reminder comes first
While a reminder is due, the home screen SHALL show it above the day's list, with the ways to answer and snooze it.

#### Scenario: Snoozed reminder
- **WHEN** a reminder is snoozed and the user opens the app
- **THEN** it is at the top, with the time it rings again

### Requirement: The next reminder is always known
When nothing more is due today, the home screen SHALL show when the next reminder is. Without any meds it SHALL offer to add one.

#### Scenario: Done for today
- **WHEN** all of today's doses are answered and the next is tomorrow at 08:00
- **THEN** the screen says that nothing more is due today and shows tomorrow 08:00

#### Scenario: No meds yet
- **WHEN** the user opens the app without any meds
- **THEN** the screen explains this and offers to add a med
