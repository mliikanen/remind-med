# Spec Delta

## ADDED Requirements

### Requirement: A med can have a note
The system SHALL let the user add, change and remove a note of several lines for each med. It SHALL keep the note exactly as entered, and SHALL NOT change it by itself.

#### Scenario: Pharmacy's instructions
- **WHEN** the user saves a med with the pharmacy's instructions as its note
- **THEN** opening the med shows them word for word, with their line breaks

#### Scenario: Med from an earlier version
- **WHEN** the app is updated from a version without notes
- **THEN** each med is as it was, with an empty note

### Requirement: Notes are protected like names
A note SHALL NOT be readable before the phone is first unlocked after a restart.

#### Scenario: Reminder before the first unlock
- **WHEN** a reminder rings before the phone is first unlocked
- **THEN** it rings without the med's name or its note
