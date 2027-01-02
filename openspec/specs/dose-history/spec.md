# dose-history Specification

## Purpose

Lets the user see on a calendar how much of each day's meds was taken, and look back at which doses were taken, skipped or missed.

## Requirements

### Requirement: A month shows how much of each day was taken
The history SHALL show one month at a time as a calendar with the number of each day, whose weeks start on the day that the phone uses. Each day with doses SHALL have a circle: open if none of them is taken, half filled if some are, and filled if all are. All doses of the day SHALL count, whether skipped, missed, still to be answered or still to come.

#### Scenario: Past days
- **WHEN** all doses were taken on Monday, one of two was skipped on Tuesday, and all were missed on Wednesday
- **THEN** Monday has a filled circle, Tuesday a half filled one and Wednesday an open one

#### Scenario: Middle of today
- **WHEN** the morning dose was taken and the evening dose is still to come
- **THEN** today has a half filled circle, which is filled once the evening dose is taken

#### Scenario: Coming days
- **WHEN** a med is planned for a later day of this month
- **THEN** that day has an open circle

#### Scenario: Day without doses
- **WHEN** a day has no doses
- **THEN** it has its number and no circle

#### Scenario: First day of the week
- **WHEN** the phone is set to start weeks on Sunday
- **THEN** the calendar's first column is Sunday

### Requirement: Today stands out
Today SHALL have a brighter colour than past and coming days, also when another day is chosen. Coming days SHALL be distinctly fainter than past ones.

#### Scenario: Another day chosen
- **WHEN** the user chooses a day of last week
- **THEN** that day is shown as chosen, and today still has its brighter colour

#### Scenario: Rest of the month
- **WHEN** a med is planned for every day of this month
- **THEN** the circles and numbers after today are distinctly fainter than those before it

#### Scenario: Answer recorded for a coming day
- **WHEN** a dose of tomorrow was already taken, as told by a phone in another time zone
- **THEN** tomorrow's circle is filled as far as its doses are taken, in the faint colours of coming days

### Requirement: Marks don't depend on colour
How much was taken SHALL be visible from the shape alone, and screen readers SHALL say each day's date, whether it is today, and how many of its doses are taken.

#### Scenario: Screen reader
- **WHEN** a screen reader reads a day on which one of two doses was taken
- **THEN** it says the date and that 1 of 2 doses is taken

### Requirement: A day lists its doses
The history SHALL list the doses of the chosen day by the time they rang or will ring, with the name and amount they had then, and whether each was taken, skipped, missed, is still due or is to come. A dose that the user answered SHALL have the time of the answer, with the date if that was another day.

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
- **THEN** those doses are still listed and count for the circles

#### Scenario: Coming day
- **WHEN** the user chooses a later day of this month on which a med is planned for 20:00
- **THEN** the dose is listed at 20:00 as upcoming

#### Scenario: No doses
- **WHEN** the user chooses a past day without recorded doses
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
The history SHALL open on the present month with today chosen. When the user goes to another month, its last day with recorded doses SHALL be chosen.

#### Scenario: Opened
- **WHEN** the user opens the history in the afternoon, after taking the morning dose
- **THEN** it shows this month and lists today's doses, with the morning dose as taken

#### Scenario: Month before
- **WHEN** the user goes back to a month whose last doses were on the 28th
- **THEN** the 28th is chosen and its doses are listed

### Requirement: Months with records can be reached
The user SHALL be able to go month by month back to the one with the first recorded dose, and forward to the present one, but not further. Without any meds or recorded doses the screen SHALL say that doses appear here once a med is added.

#### Scenario: First month
- **WHEN** the first dose was recorded in November and the user has gone back to November
- **THEN** the history can't go back any further

#### Scenario: New user
- **WHEN** there are no meds and no recorded doses
- **THEN** the screen explains that doses appear here once a med is added

### Requirement: The history is up to date
While it is open, the history SHALL follow answers given on this phone and those that arrive from the user's other phones, and SHALL move on to the new day at midnight if today was chosen.

#### Scenario: Answer from another phone
- **WHEN** a dose that this phone recorded as missed turns out to have been taken on another phone
- **THEN** the history shows it as taken, and the day's circle changes with it

#### Scenario: New phone
- **WHEN** the user signs in on a new phone to an account with doses from earlier months
- **THEN** those doses are in the history once they have arrived

### Requirement: The history is also a list of days
The user SHALL be able to switch the history between the calendar and a list of days, which SHALL show the same month: switching SHALL keep the month, in both directions. The history SHALL open on the calendar. The list SHALL have the days of the month with the latest first, from today or the month's last day back to the month's first day, but none from before the first recorded dose. Coming days SHALL NOT be in it.

#### Scenario: Switched in the present month
- **WHEN** the user switches to the list on January 11
- **THEN** it starts with January 11 as today, followed by January 10

#### Scenario: Earlier month
- **WHEN** the calendar shows December and the user switches to the list
- **THEN** it shows December from the 31st down, and the month before and after can be reached as on the calendar

#### Scenario: Back to the calendar
- **WHEN** the user goes from December to November in the list and switches to the calendar
- **THEN** the calendar shows November

#### Scenario: Chosen day
- **WHEN** January 5 is chosen on the calendar, and the user switches to the list and back
- **THEN** January 5 is still chosen

#### Scenario: First dose in the middle of a month
- **WHEN** the first recorded dose was on November 20 and the list shows November
- **THEN** its last entry is November 20

#### Scenario: Phone turned
- **WHEN** the phone is turned while the list is open
- **THEN** the list is still open, in the same month

### Requirement: Each day of the list names its meds by what became of them
Each day SHALL say how many of its doses were taken, and SHALL name its meds in groups, in the order missed, skipped, due, waiting, upcoming and taken, leaving out empty groups. Each med SHALL have the name it had then and the times its doses of that group were planned for. The groups SHALL be told apart by words, not only by colour.

#### Scenario: Few missed among many taken
- **WHEN** five doses of a day were taken and the one of Magnesium at 20:00 was missed
- **THEN** the day says that 5 of 6 doses were taken, and Magnesium at 20:00 comes first, as missed

#### Scenario: Same med twice
- **WHEN** Iron was taken at 8:00 and at 20:00
- **THEN** it is named once as taken, with both times

#### Scenario: Same med with different outcomes
- **WHEN** Iron was taken at 8:00 and missed at 20:00
- **THEN** it is among the missed with 20:00, and among the taken with 8:00

#### Scenario: Today
- **WHEN** today's evening dose is still to come
- **THEN** it is among today's upcoming ones

### Requirement: Gaps in the list are clear but short
Days without recorded doses that follow each other SHALL be one entry with their first and last date, which says that no doses were recorded.

#### Scenario: Phone was off for days
- **WHEN** nothing was recorded from January 3 to 5
- **THEN** the list has one entry for January 3 to 5, between January 6 and January 2

#### Scenario: Month without records
- **WHEN** nothing was recorded in a month between two that have records
- **THEN** the list has one entry for the whole month
