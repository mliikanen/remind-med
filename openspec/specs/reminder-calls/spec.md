# reminder-calls Specification

## Purpose

Keeps reminders from disturbing a call, without letting a dose be forgotten because of one.

## Requirements

### Requirement: Reminders are quiet during a call
While the user is in a phone call, or in a call of an app that tells Android about it, a reminder SHALL NOT sound or vibrate, and the ringing screen SHALL NOT open by itself. An incoming call that hasn't been answered is not a call yet.

#### Scenario: Due during a call
- **WHEN** a reminder comes due while the user is in a call
- **THEN** the phone makes no sound and doesn't vibrate, and a notification shows the reminder

#### Scenario: Call in an app
- **WHEN** a reminder comes due while the user is in a video call that Android knows about
- **THEN** the phone makes no sound and doesn't vibrate

#### Scenario: Call answered while the alarm sounds
- **WHEN** a reminder is ringing and the user answers a call
- **THEN** the sound and vibration end at once, and the reminder stays active

#### Scenario: Snooze ends during a call
- **WHEN** the snooze of a reminder ends while the user is in a call
- **THEN** it stays quiet until the call ends

#### Scenario: Incoming call
- **WHEN** a reminder comes due while the phone rings for an incoming call
- **THEN** the reminder rings, and goes quiet if the call is answered

### Requirement: The reminder rings after the call
A reminder that a call kept quiet SHALL start ringing within 10 seconds of the end of the call, unless it was answered or snoozed meanwhile. It SHALL then ring like any other, with its 5 minutes counted from there.

#### Scenario: Call ends
- **WHEN** a reminder came due during a call, and the call ends
- **THEN** it rings within 10 seconds, and on a locked phone the ringing screen opens

#### Scenario: Two reminders during a call
- **WHEN** reminders at 08:00 and 08:45 came due during a call that ends at 09:00
- **THEN** one alarm rings with the meds of both

#### Scenario: App stopped during the call
- **WHEN** the app's process is killed while a reminder waits for a call to end
- **THEN** the reminder rings within 2 minutes of the end of the call

### Requirement: A reminder can be handled during the call
While a call keeps a reminder quiet, the user SHALL be able to answer or snooze it from its notification and in the app, which say that it waits for the call to end. The volume and power buttons SHALL keep what they do in a call.

#### Scenario: Answered during the call
- **WHEN** the user opens the reminder from its notification during a call and marks its only med as taken
- **THEN** the reminder ends, and nothing rings after the call

#### Scenario: Snoozed during the call
- **WHEN** the user snoozes the reminder from its notification at 08:10, and the call ends at 08:12
- **THEN** it rings at 08:20

#### Scenario: Volume during the call
- **WHEN** the user presses a volume button during the call, also with the reminder open
- **THEN** the call's volume changes and the reminder isn't snoozed

### Requirement: A call can't silence a reminder for good
Once a call has kept reminders quiet for 2 hours, they SHALL ring although the call goes on, and so SHALL others until that call ends.

#### Scenario: Very long call
- **WHEN** a reminder came due at 09:00 during a call, and the call still goes on at 11:00
- **THEN** it rings at 11:00

#### Scenario: App that doesn't end its call
- **WHEN** an app goes on telling Android that it is in a call for the whole day
- **THEN** the first reminder rings 2 hours late, and the ones after it on time

### Requirement: Each phone looks at its own calls
A call SHALL keep quiet only the phone it is on.

#### Scenario: Call on one of two phones
- **WHEN** two phones with the same account have a reminder due, and one of them is in a call
- **THEN** the other rings as usual, and an answer there ends the reminder on both
