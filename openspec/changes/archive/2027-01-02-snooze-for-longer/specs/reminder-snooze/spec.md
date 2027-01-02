## MODIFIED Requirements

### Requirement: Snooze by button
The ringing screen and the home screen SHALL offer snoozes of 10 minutes, 30 minutes and 1 hour with one tap each. The ringing notification SHALL offer a button that snoozes for 10 minutes. None of them SHALL need unlocking.

#### Scenario: Phone in use
- **WHEN** a reminder rings while another app is in use and the user taps snooze in the notification
- **THEN** the alarm stops and rings again 10 minutes later

#### Scenario: One hour on a locked phone
- **WHEN** a reminder rings on a locked phone at 08:00 and the user taps 1 hour
- **THEN** the alarm stops without unlocking, and the reminder rings again at 09:00

## ADDED Requirements

### Requirement: Snooze for a chosen time
Where the one-tap snoozes are, the system SHALL also let the user choose any length from 5 minutes to 4 hours, in hours and steps of 5 minutes. Opening the choice SHALL silence the alarm with a snooze of 10 minutes, which SHALL stay if nothing is chosen. The chosen length SHALL count from when the user confirms it.

#### Scenario: Chosen length
- **WHEN** the user opens the choice, picks 2 hours and 30 minutes, and confirms at 08:01
- **THEN** the reminder rings again at 10:31

#### Scenario: Nothing chosen
- **WHEN** the user opens the choice at 08:00 and cancels it
- **THEN** the alarm stays silent and the screen says that the reminder rings again at 08:10

#### Scenario: Longest
- **WHEN** the user picks 4 hours
- **THEN** no minutes can be added to them

#### Scenario: Left open
- **WHEN** the choice is still open 10 minutes after it was opened
- **THEN** the reminder rings again
