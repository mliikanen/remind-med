## MODIFIED Requirements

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
