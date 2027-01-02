# alarm-readiness Specification

## Purpose

Makes sure the user finds out that phone settings would silence or hide reminders before a dose is missed because of them.

## Requirements

### Requirement: Needed permissions are requested
On first use the system SHALL explain why reminders need notifications, and request the permission.

#### Scenario: First start
- **WHEN** the user opens the app for the first time
- **THEN** it explains the need and then shows Android's notification permission request

### Requirement: Problems are shown
The home screen SHALL warn when notifications are off, when full-screen alarms are not allowed, or when the alarm volume is at its lowest. Each warning SHALL say what it means for reminders, and link to where it can be fixed. Warnings about what can make the user miss a reminder SHALL come first and look more serious than the others.

#### Scenario: Notifications turned off
- **WHEN** notifications are turned off for the app and the user opens it
- **THEN** the home screen warns that reminders may not be seen and links to the notification settings

#### Scenario: Full-screen alarms turned off
- **WHEN** full-screen alarms are not allowed and the user opens the app
- **THEN** the home screen says that reminders still ring, that the screen stays dark, and that the volume and power buttons don't snooze until the notification is tapped

#### Scenario: Both turned off
- **WHEN** neither notifications nor full-screen alarms are allowed
- **THEN** the warning about notifications comes first, in the color of errors, and the one about full-screen alarms follows in a softer color

#### Scenario: Problem fixed
- **WHEN** the user fixes the problem and returns to the app
- **THEN** the warning is gone

### Requirement: Missing permissions don't stop the alarm
When notifications or full-screen alarms are not allowed, the system SHALL still sound due reminders and let the user answer them in the app.

#### Scenario: Full-screen alarms not allowed
- **WHEN** a reminder comes due on a locked phone where full-screen alarms are not allowed
- **THEN** it sounds and vibrates, and can be answered by opening the app
