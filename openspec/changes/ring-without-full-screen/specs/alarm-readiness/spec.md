# alarm-readiness Delta

## MODIFIED Requirements

### Requirement: Problems are shown
The home screen SHALL warn when notifications are off, when full-screen alarms are not allowed, or when the alarm volume is at its lowest. Each warning SHALL say what it means for reminders, and link to where it can be fixed.

#### Scenario: Notifications turned off
- **WHEN** notifications are turned off for the app and the user opens it
- **THEN** the home screen warns that reminders may not be seen and links to the notification settings

#### Scenario: Full-screen alarms turned off
- **WHEN** full-screen alarms are not allowed and the user opens the app
- **THEN** the home screen says that reminders still ring, that the screen stays dark, and that the volume and power buttons don't snooze until the notification is tapped

#### Scenario: Problem fixed
- **WHEN** the user fixes the problem and returns to the app
- **THEN** the warning is gone
