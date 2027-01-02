## MODIFIED Requirements

### Requirement: The most recent answer counts
When phones have different answers for the same dose, the one given last SHALL count on all of them, by the UTC time at which the user gave it and whichever arrives first. Of answers given in the same millisecond either may count, but the same one on every phone. Any answer SHALL count over missed.

#### Scenario: Older answer arrives later
- **WHEN** a dose is skipped on an offline phone at 20:05 and taken on another at 20:10, and the first phone then gets a connection
- **THEN** the dose is taken on both

#### Scenario: Skipped last
- **WHEN** a dose is taken on one phone at 20:05, and skipped at 20:10 on an offline phone that still rings
- **THEN** once both have been online, the dose is skipped on both

#### Scenario: Phones in different time zones
- **WHEN** two offline phones in different time zones answer the same dose
- **THEN** the answer that was given later in real time counts, whatever the local times were

#### Scenario: Old phone in a drawer
- **WHEN** a phone without a connection records a dose as missed that was taken on another
- **THEN** once it is online, the dose is taken on both

## ADDED Requirements

### Requirement: An answer counts from when it was chosen
The time of an answer SHALL be when the user chose it, by the clock of that phone, also if the phone had to be unlocked before the answer was recorded. That time SHALL decide also against an answer from another phone that arrives before the unlocking.

#### Scenario: Skipped elsewhere before the choice
- **WHEN** a dose is skipped on one phone at 20:01, and the user chooses to take it on a locked phone at 20:02 and unlocks that at 20:04
- **THEN** the dose is taken on both, whether the other answer arrives before or after the unlocking

#### Scenario: Skipped elsewhere during the unlocking
- **WHEN** the user chooses to take a dose on a locked phone at 20:02, it is skipped on another phone at 20:03, and the first phone is unlocked at 20:04
- **THEN** the dose is skipped on both, whether the other answer arrives before or after the unlocking
