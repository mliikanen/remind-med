# Spec Delta

## Purpose
Lets the user put right an answer that was given by mistake, so that the history is true and a med that wasn't taken is asked for again.

## ADDED Requirements

### Requirement: An answer of today can be changed
The user SHALL be able to change the answer of each dose planned for today that was taken or skipped, to the other of these, also if it was answered on another phone. It SHALL take choosing the dose, choosing the answer, and confirming. The new answer SHALL have the time at which the user confirmed it.

#### Scenario: Skipped by mistake
- **WHEN** the user skips a dose of 08:00 by mistake, opens it on Today, chooses taken and confirms at 08:03
- **THEN** Today and the history show the dose as taken, at 08:03

#### Scenario: Cancelled
- **WHEN** the user opens an answered dose and closes the dialog without confirming
- **THEN** the answer stays as it was

#### Scenario: Not answered
- **WHEN** a dose of today is upcoming, due, waiting or missed
- **THEN** it can't be opened this way

### Requirement: An answer can be taken back
The user SHALL be able to take back an answer, so that the dose is due again as if it had never been answered. This SHALL be offered only while the med is in use, and no later dose of it has come due.

#### Scenario: Not taken after all
- **WHEN** the user takes back the answer of a dose
- **THEN** it is at the top of Today with the due meds, and can be taken, skipped and snoozed

#### Scenario: Next dose has come due
- **WHEN** the morning dose was taken, the evening dose of the same med has come due, and the user opens the morning dose
- **THEN** it can be changed to skipped, but not taken back

#### Scenario: Med paused since
- **WHEN** the user opens an answered dose of a med that was paused or deleted after that
- **THEN** it can be changed to the other answer, but not taken back

### Requirement: A dose taken back rings after a pause
When nothing else is due, the reminder of a dose taken back SHALL stay quiet for 5 minutes, and then ring as an unanswered reminder does. When another reminder is due, the dose SHALL join it without changing when that rings.

#### Scenario: Nothing else due
- **WHEN** the user takes back an answer at 08:10 and does nothing more
- **THEN** the phone stays quiet, shows that the reminder rings again at 08:15, and rings then

#### Scenario: Others are snoozed
- **WHEN** a reminder is snoozed until 08:30 and the user takes back an answer at 08:10
- **THEN** both ring at 08:30

#### Scenario: Restart during the pause
- **WHEN** the phone is restarted at 08:12, within the 5 minutes
- **THEN** the reminder still rings at 08:15

### Requirement: Waits follow the corrected answer
When the answer of a med that is taken on its own is changed, the other meds SHALL wait as the new answer says: from its time if it is taken, not at all if it is skipped, and until it is answered if the answer was taken back.

#### Scenario: Taken back
- **WHEN** a med that others wait for 30 minutes after was marked as taken at 07:00, and the user takes that back at 07:10
- **THEN** the other meds don't ring before it is answered

#### Scenario: Changed to skipped
- **WHEN** the same answer is changed to skipped at 07:10, and another med is waiting
- **THEN** the other med is asked for at once
