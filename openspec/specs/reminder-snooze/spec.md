# reminder-snooze Specification

## Purpose

Lets the user postpone a ringing reminder without looking at the phone or unlocking it, while making sure the reminder comes back.

## Requirements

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

### Requirement: The power button snoozes
While the ringing screen is showing, pressing the power button SHALL snooze the reminder for 10 minutes. If a longer snooze was just set with the volume keys, that one SHALL be kept.

#### Scenario: Power while ringing
- **WHEN** a reminder rings on a locked phone and the user presses the power button
- **THEN** the alarm stops, the screen stays off, and the reminder rings again 10 minutes later

#### Scenario: Power after volume presses
- **WHEN** the user presses a volume key three times and then the power button
- **THEN** the reminder rings again 30 minutes after the third volume press

### Requirement: Presses add up
Each further volume press within 3 seconds of the previous one SHALL add 10 minutes, up to 60 minutes. The snooze SHALL be counted from the latest press.

#### Scenario: Three presses
- **WHEN** the user presses a volume key three times, each within 3 seconds of the previous one
- **THEN** the reminder rings again 30 minutes after the third press

#### Scenario: Maximum reached
- **WHEN** the user presses a volume key eight times in a row
- **THEN** the snooze is 60 minutes

### Requirement: The snooze is confirmed
The system SHALL confirm every counted press with a short vibration and show the total snooze and the time the reminder will ring again.

#### Scenario: Confirmation
- **WHEN** the user presses a volume key twice at 20:00
- **THEN** the phone vibrates briefly for each press and the screen shows 20 minutes and 20:20

### Requirement: Snooze by button
The ringing screen and the ringing notification SHALL each offer a button that snoozes for 10 minutes.

#### Scenario: Phone in use
- **WHEN** a reminder rings while another app is in use and the user taps snooze in the notification
- **THEN** the alarm stops and rings again 10 minutes later

### Requirement: Snoozing never answers a dose
Setting a snooze SHALL NOT mark any med as taken, skipped or missed, and a reminder SHALL be snoozable any number of times. When a snooze ends, doses older than 12 hours can become missed, as after any quiet period (see `alarm-recovery`).

#### Scenario: Repeated snooze
- **WHEN** a reminder that came due within the last 12 hours is snoozed, rings again and is snoozed again
- **THEN** all its unanswered meds are still unanswered and it rings again after the second snooze

### Requirement: A snoozed reminder can be answered early
While a reminder is snoozed, the system SHALL show when it rings next and let the user answer it without waiting.

#### Scenario: Taken during the snooze
- **WHEN** the user marks all meds of a snoozed reminder as taken
- **THEN** the reminder ends and doesn't ring again
