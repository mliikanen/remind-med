# Spec Delta

## ADDED Requirements

### Requirement: Filled-in values are highlighted
The system SHALL highlight each value in the form that filling in from the note added or changed: the name, a clock time, an amount, the days, the last day, and being taken on its own with its wait. It SHALL NOT highlight a value that stayed as it was.

#### Scenario: New med
- **WHEN** the user has entered only a name and a note that says "1 tabletti aamulla ja 2 tablettia illalla 10 päivän ajan", and fills in the form
- **THEN** both times, both amounts and the last day are highlighted, and the name, the days and the first day aren't

#### Scenario: Only the amount is new
- **WHEN** a med has 1 tablet at 08:00 and its new note says 2 tablets in the morning
- **THEN** the amount is highlighted, and the time 08:00 isn't

#### Scenario: Time chosen by the app
- **WHEN** the note says how many times a day but not when, and the app chooses the times
- **THEN** the added times are highlighted, besides being marked as chosen by the app

#### Scenario: Nothing changed
- **WHEN** the form already has everything that the note says
- **THEN** nothing more is highlighted

### Requirement: A highlight lasts until its value is changed
A value SHALL stay highlighted until the user changes it, undoes filling in, or leaves the form by saving or discarding. Changing one value SHALL NOT remove the highlight of another. Filling in again SHALL keep the highlights of values that it doesn't change.

#### Scenario: One value corrected
- **WHEN** two amounts were filled in and the user changes one of them
- **THEN** that amount is no longer highlighted, and the other still is

#### Scenario: Filled in twice
- **WHEN** the form was filled in and the user fills it in again from the same note
- **THEN** the values from the first time are still highlighted

#### Scenario: Undone
- **WHEN** the user undoes filling in
- **THEN** the highlights are as they were before it

#### Scenario: Opened again
- **WHEN** the user saves the med and opens it again
- **THEN** nothing is highlighted

### Requirement: Highlights don't depend on color alone
A highlighted value SHALL also have an icon, and screen readers SHALL say that it was filled in from the note. The list of what changed SHALL have the same color and icon.

#### Scenario: Screen reader
- **WHEN** a screen reader reads an amount that was filled in from the note
- **THEN** it says the amount, and that it was filled in from the note

#### Scenario: Value with a problem
- **WHEN** a highlighted value has a problem that keeps the med from being saved
- **THEN** the problem shows as it does without a highlight
