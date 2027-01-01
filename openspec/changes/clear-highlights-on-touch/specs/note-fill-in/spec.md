# Spec Delta

## RENAMED Requirements

- FROM: `### Requirement: A highlight lasts until its value is changed`
- TO: `### Requirement: A highlight lasts until the user turns to its value`

## MODIFIED Requirements

### Requirement: A highlight lasts until the user turns to its value
A value SHALL stay highlighted until it gets the focus or the user taps or changes it, clears all highlights, undoes filling in, or leaves the form by saving or discarding. This SHALL NOT remove the highlight of another value. Filling in again SHALL keep the highlights of values that it doesn't change.

#### Scenario: Tapped and left as it is
- **WHEN** the user taps a highlighted clock time and closes the clock without choosing another
- **THEN** that time is no longer highlighted, and its amount still is

#### Scenario: Moved to with the keyboard
- **WHEN** the focus moves from one amount to the next, highlighted one
- **THEN** the next amount is no longer highlighted

#### Scenario: Already in the field
- **WHEN** the name has the focus while it is filled in
- **THEN** it is highlighted, until the user taps or changes it

#### Scenario: Value with several parts
- **WHEN** the days are highlighted and the user taps the number of days
- **THEN** the days and their number are no longer highlighted

#### Scenario: One value corrected
- **WHEN** two amounts were filled in and the user changes one of them
- **THEN** that amount is no longer highlighted, and the other still is

#### Scenario: Only scrolled past
- **WHEN** the user scrolls through the form, or a screen reader reads a highlighted value
- **THEN** it is still highlighted

#### Scenario: Filled in twice
- **WHEN** the form was filled in and the user fills it in again from the same note
- **THEN** the values from the first time that the user hasn't turned to are still highlighted, and the others aren't

#### Scenario: Undone
- **WHEN** the user undoes filling in
- **THEN** the highlights are as they were before it

#### Scenario: Phone turned, or app closed in the background
- **WHEN** some values are highlighted, and the user turns the phone, or comes back to the form after Android closed the app in the background
- **THEN** the same values are highlighted as before, and no others

#### Scenario: Opened again
- **WHEN** the user saves the med and opens it again
- **THEN** nothing is highlighted

### Requirement: Filling in can be undone
The system SHALL let the user undo in one step everything that was filled in, until they change the form again or say that they have seen what was filled in. Turning to a highlighted value without changing it SHALL NOT end this.

#### Scenario: Undo
- **WHEN** the form was filled in and the user undoes it
- **THEN** the form is as it was before, with the note unchanged

#### Scenario: Undo after looking at a value
- **WHEN** the user taps a highlighted amount, doesn't change it, and undoes filling in
- **THEN** the form is as it was before, with the note unchanged

## ADDED Requirements

### Requirement: All highlights can be cleared at once
The list of what was filled in SHALL have an action with which the user says that they have seen it. It SHALL clear every highlight in the form, those from earlier fillings included, and close the list. It SHALL NOT change any value.

#### Scenario: Got it
- **WHEN** the form was filled in and the user chooses "Got it"
- **THEN** nothing is highlighted, the list is gone, and every value is as it was filled in

### Requirement: Losing a highlight is shown
A highlight that goes away SHALL fade within half a second, and the user SHALL be able to use the form meanwhile. A highlight that appears SHALL be there at once. When the phone is set to remove animations, highlights SHALL go away at once too.

#### Scenario: Highlight fades
- **WHEN** the user taps a highlighted amount and types at once
- **THEN** the color and the icon fade, and everything typed is in the field

#### Scenario: Animations removed
- **WHEN** the phone is set to remove animations and the user taps a highlighted amount
- **THEN** its highlight is gone at once
