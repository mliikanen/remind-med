## ADDED Requirements

### Requirement: A snooze holds back what comes due
While a reminder is snoozed, a med that comes due SHALL NOT ring or end the snooze. It SHALL be shown as due, and SHALL ring together with the snoozed meds when the snooze ends. If every snoozed med is answered before that, the meds that came due meanwhile SHALL ring at once.

#### Scenario: Other meds during a snooze
- **WHEN** a med is snoozed from 08:00 until 08:40, and other meds are due at 08:31 and 08:35
- **THEN** nothing rings until 08:40, and then one alarm asks for all of them

#### Scenario: Next dose of the same med
- **WHEN** a med's dose of 08:00 is snoozed until 08:40, and its next dose is due at 08:30
- **THEN** the dose of 08:00 is recorded as missed, and the alarm asks for the new one at 08:40

#### Scenario: Snoozed meds answered early
- **WHEN** a med is snoozed until 08:40, another came due at 08:31, and the user marks the snoozed one as taken at 08:35
- **THEN** the alarm rings at 08:35 for the other

#### Scenario: A med taken on its own is taken early
- **WHEN** a med is snoozed until 08:40, a med taken on its own with a 10-minute wait came due at 08:20, and it is taken at 08:25
- **THEN** the snoozed med still rings at 08:40
