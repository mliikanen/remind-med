# Spec Delta

## ADDED Requirements

### Requirement: Where a note was read is shown
When the service can read a note either online or on the phone, the system SHALL say after filling in which one it was, and if it was the phone because reading online failed, why.

#### Scenario: Read on the phone
- **WHEN** automatic reading is chosen, and a note is read on the phone for lack of a connection
- **THEN** the form says that it was read on the phone because there was no connection, and asks to check it as it does for every note

### Requirement: Notes aren't kept or trained on
A service that passes notes on to other companies SHALL be told not to use ones that keep the note or train on it. Before a service is chosen, the system SHALL say if it keeps notes for a time, such as to find misuse.

#### Scenario: Service that keeps notes for a time
- **WHEN** the user looks at Google Gemini before choosing it
- **THEN** the system says that Google keeps what is sent for a limited time to find misuse

## MODIFIED Requirements

### Requirement: Only the note is sent
The system SHALL send only the text of the note to the connected service, and no other data about the user's meds. With a service that uses the app's own account, the request SHALL also have what proves that it comes from the app and from a signed-in user, and nothing else about the user. The form SHALL show which service the note goes to.

#### Scenario: What is sent
- **WHEN** the user fills in from the note of a med named "Thyroxine"
- **THEN** the request has the note's text, and not the med's name or its current schedule
