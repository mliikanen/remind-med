## ADDED Requirements

### Requirement: Answers and snoozes stay in view
However many meds a ringing reminder has, the ringing screen SHALL keep in view the action that answers them all and the ways to snooze, and let the user scroll the meds behind them. It SHALL be visible that the meds go on behind those actions. This SHALL hold also with the largest text size of the phone, in upright position.

#### Scenario: Many meds
- **WHEN** a reminder rings with six meds
- **THEN** take all and every way to snooze are in view without scrolling, and each med can be scrolled into view and answered

#### Scenario: A snooze is being set
- **WHEN** the user snoozes that reminder with the volume buttons
- **THEN** the length of the snooze is shown, and take all and the ways to snooze stay where they were

#### Scenario: Large text
- **WHEN** a reminder with two meds rings on a phone with the largest text size
- **THEN** take all and every way to snooze are in view, and both meds can be scrolled into view and answered
