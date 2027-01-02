# Spec Delta

## Purpose

Lets the user look back at which doses were taken, skipped or missed on past days, on a calendar.

## ADDED Requirements

### Requirement: A month shows how each day went
The history SHALL show one month at a time as a calendar, whose weeks start on the day that is usual for the phone's language and region. Each day before today with recorded doses SHALL have a mark for the first of these that fits: a dose was missed, a dose was skipped, or all were taken. A day with a dose that is still to be answered SHALL have no mark.

#### Scenario: Different days
- **WHEN** all doses were taken on Monday, one was skipped on Tuesday, and one was skipped and another missed on Wednesday
- **THEN** Monday is marked as taken, Tuesday as skipped and Wednesday as missed

#### Scenario: Day without doses
- **WHEN** no dose came due on a day
- **THEN** the day has no mark

#### Scenario: Still to be answered
- **WHEN** it is past midnight and a dose from yesterday evening is snoozed
- **THEN** yesterday has no mark until the dose is answered

### Requirement: Marks don't depend on colour
The marks SHALL differ in shape as well as in colour, and screen readers SHALL say each day's date and mark.

#### Scenario: Screen reader
- **WHEN** a screen reader reads a day on which a dose was missed
- **THEN** it says the date and that a dose was missed

### Requirement: A day lists its doses
The history SHALL list the recorded doses of the chosen day by the time they rang, with the name and amount they had then, and whether each was taken, skipped, missed or is still due. A dose that the user answered SHALL have the time of the answer, with the date if that was another day.

#### Scenario: Taken late
- **WHEN** the user chooses a day on which a dose of 20:00 was taken at 20:40
- **THEN** the dose is listed at 20:00 as taken at 20:40

#### Scenario: Answered after midnight
- **WHEN** a dose of 23:30 was taken at 00:10
- **THEN** it is listed on the day it was planned for, as taken at 00:10 with the date of the next day

#### Scenario: Name changed since
- **WHEN** a med was renamed after the dose was taken
- **THEN** the dose has the name that the med had then

#### Scenario: Deleted med
- **WHEN** a med was deleted after some of its doses were recorded
- **THEN** those doses are still listed and count for the marks

#### Scenario: Nothing recorded
- **WHEN** the user chooses a day without recorded doses
- **THEN** the screen says that no doses were recorded that day

### Requirement: Travelling doesn't change the history
A dose SHALL stay on the day and at the time it was planned for, and its answer at the date and time that the clock of the answering phone showed then, also when the time zone changes later or another phone shows them. For answers given before the app saved this, the phone's present time zone SHALL be used.

#### Scenario: Flight to another time zone
- **WHEN** Monday's dose of 20:00 was taken at 20:05 in Helsinki, and the user looks at the history in Tokyo
- **THEN** the dose is on Monday at 20:00, as taken at 20:05

#### Scenario: Taken on a journey
- **WHEN** a dose of 20:00 was taken at 20:10 in Tokyo, and the user looks at the history back in Helsinki
- **THEN** the dose is listed at 20:00, as taken at 20:10

#### Scenario: Phones in different time zones
- **WHEN** a dose was taken at 20:10 on a phone in Tokyo, and a phone in Helsinki with the same account shows it
- **THEN** it says taken at 20:10

### Requirement: The latest day comes first
The history SHALL open on the present month with today chosen. When the user goes to another month, its last day with recorded doses SHALL be chosen. Days after today SHALL NOT be available.

#### Scenario: Opened
- **WHEN** the user opens the history in the afternoon, after taking the morning dose
- **THEN** it shows this month and lists the morning dose as taken

#### Scenario: Month before
- **WHEN** the user goes back to a month whose last doses were on the 28th
- **THEN** the 28th is chosen and its doses are listed

### Requirement: Months with records can be reached
The user SHALL be able to go month by month back to the one with the first recorded dose, and forward to the present one, but not further. Without any recorded dose the screen SHALL say that doses appear here once they have come due.

#### Scenario: First month
- **WHEN** the first dose was recorded in November and the user has gone back to November
- **THEN** the history can't go back any further

#### Scenario: New user
- **WHEN** no dose has come due yet
- **THEN** the screen explains that doses appear here once they have come due

### Requirement: The history is up to date
While it is open, the history SHALL follow answers given on this phone and those that arrive from the user's other phones, and SHALL move on to the new day at midnight if today was chosen.

#### Scenario: Answer from another phone
- **WHEN** a dose that this phone recorded as missed turns out to have been taken on another phone
- **THEN** the history shows it as taken, and the day's mark changes with it

#### Scenario: New phone
- **WHEN** the user signs in on a new phone to an account with doses from earlier months
- **THEN** those doses are in the history once they have arrived
