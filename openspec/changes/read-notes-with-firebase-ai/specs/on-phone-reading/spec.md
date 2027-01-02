# Spec Delta

## Purpose

Lets notes be read by the phone's own language model, so that they don't have to leave the phone, and is honest about it making more mistakes.

## ADDED Requirements

### Requirement: Notes can be kept on the phone
The user SHALL be able to choose that notes are read only on the phone. While that is chosen, the system SHALL NOT send a note anywhere, also when the user is signed in and when the phone can't read it.

#### Scenario: Signed in
- **WHEN** the user is signed in, has chosen reading only on the phone, and fills in from a note
- **THEN** it is read on the phone, and nothing of it is sent

#### Scenario: The phone fails
- **WHEN** only reading on the phone is chosen, and the phone's model can't read the note
- **THEN** the system says so, leaves the form as it was, and doesn't send the note

#### Scenario: Signing in later
- **WHEN** the user has chosen reading only on the phone and then signs in
- **THEN** the choice stays as it was

### Requirement: Automatic reading
When the user has chosen automatic reading, the system SHALL read a note online if the user is signed in, and on the phone if they aren't or if the service can't be reached or used. It SHALL NOT ask the phone's model again about a note whose online answer was refused. Both together SHALL take at most 30 seconds.

#### Scenario: Signed in
- **WHEN** automatic reading is chosen, and the user is signed in and has a connection
- **THEN** the note is read online

#### Scenario: Not signed in
- **WHEN** automatic reading is chosen and the user isn't signed in
- **THEN** the note is read on the phone without being sent

#### Scenario: No connection
- **WHEN** automatic reading is chosen, the user is signed in, and there is no connection or the service is busy
- **THEN** the note is read on the phone

#### Scenario: Neither is possible
- **WHEN** automatic reading is chosen, and the phone has no model and the user isn't signed in
- **THEN** nothing is sent, and the system offers signing in

### Requirement: Lower quality is told beforehand
Where reading on the phone can be chosen, the system SHALL say what its mistakes are like. If it didn't pass the app's evaluation, the system SHALL say so and use it, also as a part of automatic reading, only if the user confirms.

#### Scenario: Choosing
- **WHEN** the phone's model hasn't passed the evaluation, and the user chooses either way of reading
- **THEN** the system says why reading on the phone isn't recommended, and takes the choice only if the user confirms

### Requirement: The phone's model is downloaded only on request
If the phone can have the model but doesn't, the system SHALL offer to download it, and SHALL NOT start that by itself. It SHALL show how the download goes, and notes SHALL be readable online meanwhile if that is chosen.

#### Scenario: Not downloaded yet
- **WHEN** reading only on the phone is chosen and the model hasn't been downloaded
- **THEN** the system offers the download, and reads notes after it is done

#### Scenario: Download fails
- **WHEN** the download ends without a connection
- **THEN** the system says so and offers it again

#### Scenario: Phone without the model
- **WHEN** the phone can't have the model
- **THEN** reading only on the phone can't be chosen, the system says why, and automatic reading works online only
