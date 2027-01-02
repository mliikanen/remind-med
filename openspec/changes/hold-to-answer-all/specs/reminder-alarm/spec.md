## ADDED Requirements

### Requirement: All meds are answered only by holding
With touch, the actions that answer all meds SHALL have to be held for a moment, and SHALL show how much of it is left. Letting go or sliding off earlier SHALL answer nothing. Without touch, such as with a screen reader, a switch or a keyboard, they SHALL work without holding.

#### Scenario: Held
- **WHEN** the user holds the action that takes all until it is full
- **THEN** all the listed meds are recorded as taken, without waiting for the finger to be lifted

#### Scenario: Tapped
- **WHEN** the user only taps the action that takes or skips all
- **THEN** nothing is answered, and the alarm goes on

#### Scenario: Held again
- **WHEN** the user lets go when the action is half full, and holds it again a moment later
- **THEN** it goes on from what was left, which has become less meanwhile

#### Scenario: Slid off
- **WHEN** the finger slides off the action before it is full
- **THEN** nothing is answered

#### Scenario: Locked phone
- **WHEN** the user holds the action on a locked phone until it is full
- **THEN** the phone asks to be unlocked, and the meds are answered once it is

#### Scenario: The meds change meanwhile
- **WHEN** a med joins the reminder, or is answered on another phone, while the action is held
- **THEN** nothing is answered until the action has been held for the full time again

#### Scenario: Screen reader
- **WHEN** the user double-taps the action that takes all with a screen reader, in a reminder with three meds
- **THEN** the three are answered at once, and the screen reader has said beforehand what the double tap does

#### Scenario: Animations turned off
- **WHEN** animations are turned off in the phone's settings
- **THEN** the action has to be held just as long
