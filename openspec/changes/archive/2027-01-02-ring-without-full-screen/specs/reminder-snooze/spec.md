# reminder-snooze Delta

## MODIFIED Requirements

### Requirement: Volume keys snooze on the lock screen
While the ringing screen is showing on a locked phone, pressing either volume key SHALL silence the reminder at once and snooze it for 10 minutes, without unlocking and without changing the volume.

#### Scenario: One press
- **WHEN** a reminder rings on a locked phone and the user presses volume down once
- **THEN** the sound and vibration stop, and the reminder rings again 10 minutes later

#### Scenario: Key held down
- **WHEN** the user holds a volume key down
- **THEN** it counts as one press

#### Scenario: Only the notification is showing
- **WHEN** a reminder rings without full-screen alarms, and the user presses a volume key before tapping the notification
- **THEN** the reminder isn't snoozed and keeps ringing
