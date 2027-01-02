# Spec Delta

## ADDED Requirements

### Requirement: Taking back an answer counts on all phones
An answer that was changed or taken back on one phone SHALL be changed or taken back on all. Of answers and takings back, the one given last SHALL count, by the same time as answers do.

#### Scenario: Taken back
- **WHEN** a dose was taken at 08:05 and both phones show that, and the user takes it back on one at 08:10
- **THEN** the other shows it as due too, and rings for it after the same pause of 5 minutes, counted from when it heard of it

#### Scenario: Answered later on an offline phone
- **WHEN** an answer is taken back at 08:10, and an offline phone that still asks for the dose records it as taken at 08:12
- **THEN** once both have been online, the dose is taken on both

#### Scenario: Older answer arrives later
- **WHEN** an answer is taken back at 08:10, and another phone's answer of 08:05 arrives after that
- **THEN** the dose stays due

#### Scenario: Heard of too late
- **WHEN** a phone hears of an answer that was taken back after the next dose of that med has come due there
- **THEN** it records the earlier dose as missed, and doesn't ring for it
