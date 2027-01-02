## ADDED Requirements

### Requirement: The note of a due med can be read
Wherever a due reminder lists its meds by name, the system SHALL show which of them have a note, and let the user show and hide the whole note, as it is saved now. Showing or hiding it SHALL NOT answer the med or end the alarm. A note SHALL NOT be shown before the user asks for it. A note of nothing but spaces and line breaks SHALL count as none.

#### Scenario: One of several
- **WHEN** Iron and Magnesium are due, only Magnesium has a note, and the user taps Magnesium
- **THEN** its note is shown with its line breaks, both meds are still unanswered, and Iron offers no note

#### Scenario: Empty note
- **WHEN** a med is due whose note is a single line break
- **THEN** nothing on its card says that it has a note

#### Scenario: The others are answered
- **WHEN** two meds with notes are due, both notes are hidden, and the user answers one of the meds
- **THEN** the note of the other stays hidden

### Requirement: Notes need an unlocked phone
On a locked phone the system SHALL show that a med has a note, but SHALL ask the user to unlock the phone before it shows the note, and then show it without being asked again. The alarm SHALL go on meanwhile. A phone without a PIN or other secure lock SHALL show it at once. No notification SHALL contain a note.

#### Scenario: Unlocked to read
- **WHEN** a reminder rings on a locked phone, and the user taps a med that has a note and unlocks the phone
- **THEN** the note is shown, nothing is answered, and the alarm goes on

#### Scenario: Unlocking cancelled
- **WHEN** the user taps the med but doesn't unlock the phone
- **THEN** the note stays hidden

#### Scenario: Locked again
- **WHEN** a note is shown on the ringing screen, and the phone is locked and its screen turned on again
- **THEN** the note is hidden
