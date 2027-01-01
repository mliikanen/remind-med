# med-schedules Specification

## Purpose

Lets the user describe which meds they take, how much and when, so that every dose gets its reminder and nothing else does.

## Requirements

### Requirement: Meds can be added and edited
The system SHALL let the user add and edit a med with a name, a schedule, and one or more times of day, each with its own amount in free text. It SHALL NOT save a med without a name or a time, or with the same time twice.

#### Scenario: Two times with different amounts
- **WHEN** the user adds a med with 2 tablets at 08:00 and 1 tablet at 20:00
- **THEN** its reminders ask for 2 tablets in the morning and 1 tablet in the evening

#### Scenario: Another time is added
- **WHEN** the user adds a time to a med whose last time has the amount "1 tablet"
- **THEN** the new time starts with the amount "1 tablet"

#### Scenario: Name missing
- **WHEN** the user tries to save a med without a name
- **THEN** it is not saved and the form shows what is missing

### Requirement: Unsaved edits are not lost by accident
The system SHALL ask for confirmation before the user leaves a form with unsaved edits.

#### Scenario: Back gesture
- **WHEN** the user changes a time and goes back without saving
- **THEN** the system asks whether to discard the edits

### Requirement: Every-day schedule
A med scheduled every day SHALL be due at each of its times on each day.

#### Scenario: Twice a day
- **WHEN** a med is scheduled every day at 08:00 and 20:00
- **THEN** it is due twice on each day

### Requirement: Weekday schedule
A med scheduled on chosen weekdays SHALL be due at each of its times on those weekdays only.

#### Scenario: Three days a week
- **WHEN** a med is scheduled on Monday, Wednesday and Friday at 08:00
- **THEN** it is due on those days at 08:00 and not on other days

### Requirement: Interval schedule
A med scheduled every N days SHALL be due at each of its times on its start date and on every Nth day after it.

#### Scenario: Every other day
- **WHEN** a med is scheduled every 2 days from 1 March
- **THEN** it is due on 1, 3 and 5 March, and not on 2 or 4 March

### Requirement: Cycle schedule
A med scheduled in cycles SHALL be due at each of its times during the chosen number of days on, and not during the days off that follow, repeating from its start date.

#### Scenario: 21 days on, 7 off
- **WHEN** a med is scheduled for 21 days on and 7 days off from 1 March
- **THEN** it is due from 1 to 21 March, not from 22 to 28 March, and again from 29 March

### Requirement: Start and end dates
A med SHALL NOT be due before its start date or after its end date. Without an end date it SHALL continue until the user changes it.

#### Scenario: Ten-day course
- **WHEN** a med taken every day starts on 1 March and ends on 10 March
- **THEN** its last dose is on 10 March, and the list of meds shows it as ended afterwards

### Requirement: The schedule is shown in words
The system SHALL show each med's schedule in plain words, and the next time it is due, in the list of meds and while it is edited.

#### Scenario: Cycle
- **WHEN** the user sets a cycle that is now in its days off
- **THEN** the system shows the days on and off and the date of the next dose

### Requirement: A med can be paused
The system SHALL let the user pause a med. It SHALL ask until when, with "Until further notice" preselected and a date as the alternative. A paused med SHALL NOT be due, and its doses SHALL NOT be recorded as missed.

#### Scenario: Until further notice
- **WHEN** the user pauses a med and accepts the preselected choice
- **THEN** it isn't due again until the user resumes it

#### Scenario: Until a date
- **WHEN** the user pauses a med until 15 March
- **THEN** it is due again from the start of 15 March without any action

#### Scenario: Resumed early
- **WHEN** the user resumes a med that is paused until 15 March on 12 March
- **THEN** its next planned time on 12 March or later is due

### Requirement: A pause doesn't shift the schedule
The days of an interval or a cycle SHALL keep counting during a pause.

#### Scenario: Cycle paused for a week
- **WHEN** a cycle that began on 1 March is paused for its second week
- **THEN** its days off still begin on the originally planned date

### Requirement: A med can be deleted
The system SHALL delete a med after the user confirms. Its reminders SHALL end, and the doses recorded so far SHALL be kept.

#### Scenario: Delete
- **WHEN** the user deletes a med and confirms
- **THEN** it is no longer listed or due

### Requirement: Stopping a med ends its ringing dose
When a med with an unanswered dose is paused or deleted, the system SHALL record that dose as skipped.

#### Scenario: Paused while ringing
- **WHEN** a reminder rings for one med only and the user pauses that med
- **THEN** the alarm stops and the dose is recorded as skipped

### Requirement: Changes apply to upcoming doses only
A change to a med SHALL apply from that moment on. It SHALL NOT make a time that has already passed due, and SHALL NOT change the name or amount of doses that have already come due.

#### Scenario: A time earlier today
- **WHEN** the user adds a med with the time 08:00 at 10:00
- **THEN** its first dose is due at 08:00 the next day

#### Scenario: Amount changed
- **WHEN** the user changes the amount from 1 to 2 tablets after the 08:00 dose was taken
- **THEN** the 08:00 dose stays recorded with 1 tablet, and the next dose asks for 2

### Requirement: Moving a time doesn't ask for a second dose
When the user moves a time whose dose has already come due that day, the new time SHALL apply from the next day.

#### Scenario: Moved later the same day
- **WHEN** the 08:00 dose was taken and the user moves that time to 09:00 at 08:30
- **THEN** the med isn't due at 09:00 that day, and is due at 09:00 from the next planned day

### Requirement: A med can have a note
The system SHALL let the user add, change and remove a note of several lines for each med. It SHALL keep the note exactly as entered, and SHALL NOT change it by itself.

#### Scenario: Pharmacy's instructions
- **WHEN** the user saves a med with the pharmacy's instructions as its note
- **THEN** opening the med shows them word for word, with their line breaks

#### Scenario: Med from an earlier version
- **WHEN** the app is updated from a version without notes
- **THEN** each med is as it was, with an empty note

### Requirement: Notes are protected like names
A note SHALL NOT be readable before the phone is first unlocked after a restart.

#### Scenario: Reminder before the first unlock
- **WHEN** a reminder rings before the phone is first unlocked
- **THEN** it rings without the med's name or its note
