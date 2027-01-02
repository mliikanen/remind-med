# reminder-grouping Specification

## Purpose

Keeps the number of interruptions low by ringing once for meds taken around the same time, while respecting meds that must be taken alone.

## Requirements

### Requirement: Doses close in time ring as one reminder
Doses planned on the same day SHALL be grouped: the earliest starts a group, and those planned within 30 minutes of it join. The group SHALL ring once, at the time of its earliest dose, and each dose SHALL keep its own planned time.

#### Scenario: Within 30 minutes
- **WHEN** meds are planned for 08:00, 08:20 and 08:30
- **THEN** one reminder rings at 08:00 with all three

#### Scenario: The window doesn't stretch
- **WHEN** meds are planned for 08:00, 08:20 and 08:40
- **THEN** a reminder rings at 08:00 with the first two, and another at 08:40

### Requirement: The grouping is proposed while editing
While the user edits a med, the system SHALL show for each of its times which meds it would ring together with and when, and SHALL let the user have the med ring on its own instead.

#### Scenario: Joining an earlier med
- **WHEN** Vitamin D is planned for 08:00 and the user gives a new med the time 08:20
- **THEN** the form shows that it will ring together with Vitamin D at 08:00

#### Scenario: Declined
- **WHEN** the user chooses to take the new med on its own
- **THEN** the form shows that it rings alone at 08:20

### Requirement: A med can be taken on its own
A med set to be taken on its own SHALL NOT be grouped. It SHALL ring at its planned time, or when it is no longer held back by another such med, in a reminder that asks for nothing else. If it comes due during a snooze, it SHALL ring when the snooze ends, before the snoozed meds.

#### Scenario: Same time as others
- **WHEN** a med taken on its own and two other meds are all planned for 08:00
- **THEN** the first reminder asks only for the med taken on its own

#### Scenario: Two meds on their own
- **WHEN** two meds taken on their own are due at the same time
- **THEN** the reminder asks for one, and for the other after the first is answered and its wait is over

#### Scenario: Comes due during a snooze
- **WHEN** other meds are snoozed until 08:40, and a med taken on its own with a 30-minute wait is due at 08:31
- **THEN** the alarm asks only for that med at 08:40, and if it is taken at 08:45, for the others at 09:15

### Requirement: Other meds wait for a med taken on its own
While a med taken on its own is due and unanswered, other meds that come due or are already unanswered SHALL be held back. Once it is taken, they SHALL be held back for its chosen wait, counted from the time it was marked as taken. The wait is 30 minutes unless the user chooses another, or none.

#### Scenario: Taken at once
- **WHEN** a med with a 30-minute wait rings at 07:30 and is taken at 07:32, and others are planned for 08:00
- **THEN** the others ring at 08:02

#### Scenario: Taken late
- **WHEN** that med is snoozed and taken at 07:50
- **THEN** the others ring at 08:20

#### Scenario: Others planned during the wait
- **WHEN** other meds are planned for 07:45 and 08:00 and the wait ends at 08:02
- **THEN** one reminder rings at 08:02 with all of them

#### Scenario: Others planned after the wait
- **WHEN** the wait ends at 08:02 and another med is planned for 09:00
- **THEN** it rings at 09:00

### Requirement: Skipping ends the wait
When a med taken on its own is skipped or missed, the system SHALL stop holding back other meds because of it.

#### Scenario: Skipped
- **WHEN** that med is skipped at 07:40 while a med planned for 07:35 is held back
- **THEN** the med planned for 07:35 rings at once

### Requirement: Held meds are shown
While other meds are held back, the system SHALL show in the app that they are waiting, and from when they will ring once that is known.

#### Scenario: During the wait
- **WHEN** a med with a 30-minute wait was taken at 07:32 and two others are due
- **THEN** the app shows that two meds are waiting until 08:02

### Requirement: Waiting survives interruptions
A wait SHALL end at the same moment whether or not the phone restarted or the app stopped in between. Doses held back by a wait SHALL NOT become missed because their planned times passed while the phone was off: for recovery, they count as due when the wait ends.

#### Scenario: Restart during the wait
- **WHEN** a wait ends at 08:02 and the phone restarts at 07:50
- **THEN** the held meds ring at 08:02

#### Scenario: Doses come due while the phone is off during the wait
- **WHEN** a wait ends at 08:40, one med is held back since 07:35, another comes due at 08:10 while the phone is off, and it is turned on at 08:20
- **THEN** both ring at 08:40 and neither is recorded as missed
