# Spec Delta

## Purpose

Lets the user choose which language model reads their notes, with their own API key, and keeps that key on the phone and out of sight.

## ADDED Requirements

### Requirement: The user chooses the engine
The system SHALL let the user choose one of the offered engines, or none. None SHALL be the choice until the user makes one.

#### Scenario: First use
- **WHEN** the app is installed
- **THEN** no engine is chosen and nothing is ever sent

#### Scenario: Turned off again
- **WHEN** the user chooses no engine after using one
- **THEN** notes are no longer sent, and the saved key is kept until the user removes it

### Requirement: The user enters their own key
The system SHALL let the user enter, replace and remove an API key for each engine. It SHALL keep each engine's key when another engine is chosen.

#### Scenario: Switching back
- **WHEN** the user has entered keys for two engines and switches from one to the other and back
- **THEN** neither key has to be entered again

#### Scenario: Removed
- **WHEN** the user removes an engine's key
- **THEN** it is deleted from the phone and that engine can't be used until a new one is entered

### Requirement: A key is never shown again
After a key is saved, the system SHALL show at most its last four characters.

#### Scenario: Settings opened later
- **WHEN** the user opens the settings after saving a key
- **THEN** they show that a key is saved and its last four characters

### Requirement: Keys stay on the phone
The system SHALL store keys encrypted with a key held by the phone's secure hardware where it has one. It SHALL NOT include them in backups, in transfers to another phone, or in the app's logs, and SHALL send a key only to its own engine.

#### Scenario: New phone
- **WHEN** the user moves to a new phone
- **THEN** the key isn't there and has to be entered again

#### Scenario: Key that can't be read
- **WHEN** a saved key can no longer be decrypted
- **THEN** the system treats it as missing and asks for it again

### Requirement: An engine can be tested
The system SHALL let the user test the chosen engine with its saved key and a made-up instruction, and SHALL say whether it works or what is wrong.

#### Scenario: Wrong key
- **WHEN** the user tests an engine with a key that it refuses
- **THEN** the system says that the key was refused

#### Scenario: No credit
- **WHEN** the engine answers that the account has no credit left
- **THEN** the system says so, apart from a refused key

### Requirement: The user is told what an engine means
Before a key is saved, the settings SHALL say that notes are sent to the chosen company when the user asks to fill in from them, that its use may cost money, and what kind of key the engine needs.

#### Scenario: Gemini
- **WHEN** the user chooses Gemini
- **THEN** the settings say that the key must be from a project with billing enabled
