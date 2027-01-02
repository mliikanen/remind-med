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
While the ringing screen is showing, pressing the power button SHALL snooze the reminder for 10 minutes at once. If a snooze was just set with the volume keys, that one SHALL be kept.

#### Scenario: Power while ringing
- **WHEN** a reminder rings on a locked phone and the user presses the power button
- **THEN** the alarm stops, the screen stays off, and the reminder rings again 10 minutes later

#### Scenario: Power after volume presses
- **WHEN** the user presses volume up three times and then the power button
- **THEN** the reminder rings again 20 minutes after the third volume press

### Requirement: Further presses set the length
After the first press, each volume up press within 2 seconds of the previous press SHALL add 5 minutes to the snooze, and each volume down press SHALL take off 5 minutes. The snooze SHALL stay between 5 minutes and 4 hours, and SHALL be counted from the latest press. A press SHALL NOT bring the sound back or end the snooze.

#### Scenario: Three presses
- **WHEN** the user presses volume up three times, each within 2 seconds of the previous one
- **THEN** the reminder rings again 20 minutes after the third press

#### Scenario: Up and down
- **WHEN** the user presses volume up four times and then volume down once, each within 2 seconds of the previous one
- **THEN** the snooze is 20 minutes

#### Scenario: Shortest
- **WHEN** the user presses volume down five times in a row
- **THEN** the snooze is 5 minutes and the alarm stays silent

#### Scenario: Maximum reached
- **WHEN** the snooze is 4 hours and the user presses volume up
- **THEN** it stays 4 hours

#### Scenario: Length settled
- **WHEN** the user presses volume up once and doesn't press again within 2 seconds
- **THEN** the snooze of 10 minutes is settled and the ringing screen closes

### Requirement: The snooze is confirmed
The system SHALL confirm every counted press with a short vibration, and show prominently the total snooze, the time the reminder will ring again, and how long the next press still counts. A press that can't change the length because of a limit SHALL vibrate twice.

#### Scenario: Confirmation
- **WHEN** the user presses volume up twice at 20:00
- **THEN** the phone vibrates briefly for each press and the screen shows 15 minutes and 20:15

#### Scenario: At the limit
- **WHEN** the snooze is 5 minutes and the user presses volume down
- **THEN** the phone vibrates twice and the snooze stays 5 minutes

### Requirement: Snooze by button
The ringing screen and the home screen SHALL offer snoozes of 10 minutes, 30 minutes and 1 hour with one tap each. The ringing notification SHALL offer a button that snoozes for 10 minutes. None of them SHALL need unlocking.

#### Scenario: Phone in use
- **WHEN** a reminder rings while another app is in use and the user taps snooze in the notification
- **THEN** the alarm stops and rings again 10 minutes later

#### Scenario: One hour on a locked phone
- **WHEN** a reminder rings on a locked phone at 08:00 and the user taps 1 hour
- **THEN** the alarm stops without unlocking, and the reminder rings again at 09:00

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

### Requirement: A snooze holds back what comes due
While a reminder is snoozed, a med that comes due SHALL NOT ring or end the snooze. It SHALL be shown as due, and SHALL ring together with the snoozed meds when the snooze ends. If every snoozed med is answered before that, the meds that came due meanwhile SHALL ring at once.

#### Scenario: Other meds during a snooze
- **WHEN** a med is snoozed from 08:00 until 08:40, and other meds are due at 08:31 and 08:35
- **THEN** nothing rings until 08:40, and then one alarm asks for all of them

#### Scenario: Next dose of the same med
- **WHEN** a med's dose of 08:00 is snoozed until 08:40, and its next dose is due at 08:30
- **THEN** the dose of 08:00 is recorded as missed, and the alarm asks for the new one at 08:40

#### Scenario: Snoozed meds answered early
- **WHEN** a med is snoozed until 08:40, another came due at 08:31, and the user marks the snoozed one as taken at 08:35
- **THEN** the alarm rings at 08:35 for the other

#### Scenario: A med taken on its own is taken early
- **WHEN** a med is snoozed until 08:40, a med taken on its own with a 10-minute wait came due at 08:20, and it is taken at 08:25
- **THEN** the snoozed med still rings at 08:40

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
