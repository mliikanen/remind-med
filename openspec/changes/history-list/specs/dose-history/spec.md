# dose-history Specification Delta

## ADDED Requirements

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

### Requirement: A day of the list opens on the calendar
Choosing a day in the list SHALL show the calendar with that day chosen and its doses listed.

#### Scenario: How late was it
- **WHEN** the user taps January 10 in the list
- **THEN** the calendar of January shows with the 10th chosen, and its doses with their amounts and the times of the answers
