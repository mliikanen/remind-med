# sync Specification

## Purpose

Keeps meds, schedules and answers the same on every phone that is signed in to the same account, while each phone can ring on its own.

## Requirements

### Requirement: Phones share meds and answers
Phones signed in to the same account SHALL have the same meds with their names, amounts, notes, schedules and pauses, and the same answers. Settings, the service that reads notes and its key SHALL stay on each phone.

#### Scenario: Med added on one phone
- **WHEN** the user adds a med on one phone, and both phones are online with the app open
- **THEN** it appears on the other within 10 seconds

#### Scenario: Med deleted on one phone
- **WHEN** the user deletes a med on one phone
- **THEN** it and its reminders are removed from the others when they next get changes, also if they were offline for weeks

### Requirement: An answer on one phone ends the alarm on all
When a dose is taken or skipped on one phone, the others SHALL stop asking for it as soon as they get the answer. A phone that is ringing with a connection SHALL get it within 10 seconds.

#### Scenario: Both ring
- **WHEN** two online phones ring for the same reminder and the user takes all on one
- **THEN** the other stops ringing within 10 seconds, and shows the doses as taken

#### Scenario: Answered before the other rings again
- **WHEN** a reminder is paused or snoozed on one phone and the user answers it on another
- **THEN** the first one ends it when it next gets changes, and at the latest within 10 seconds of ringing again

#### Scenario: One of two meds
- **WHEN** two phones ring for two meds and one of them is taken on one phone
- **THEN** the other phone goes on ringing, and asks only for the other med

#### Scenario: Med taken on its own
- **WHEN** a med that others wait for is taken on one phone
- **THEN** the other meds wait on every phone, counted from the time it was taken

### Requirement: Reminders never wait for the network
Each phone SHALL ring from its own copy of the data. A missing or slow connection, or a problem with the account, SHALL NOT delay or prevent a reminder, or keep the user from answering or changing meds.

#### Scenario: Offline
- **WHEN** a signed-in phone is offline when a reminder comes due
- **THEN** it rings on time and can be answered

#### Scenario: Before the first unlock
- **WHEN** a signed-in phone restarts and a reminder comes due before it is unlocked
- **THEN** it rings on time without showing names, and gets the other phones' answers once it is unlocked

### Requirement: Changes reach the account when possible
The system SHALL send each change as soon as there is a connection, also if the app was closed or the phone restarted in between, without the user opening the app.

#### Scenario: Answered offline
- **WHEN** the user answers a reminder offline, closes the app, and the phone gets a connection
- **THEN** the answer reaches the account without the app being opened

### Requirement: Newer data is never replaced
The system SHALL NOT replace anything in the account that needs a newer version of the app. On a phone with an older version, such a med SHALL go on ringing as that phone last knew it, and its doses can be answered, but the user SHALL NOT be able to edit, pause or delete it. Today and the settings SHALL ask to update the app.

#### Scenario: Med from a newer version
- **WHEN** a med has been changed on another phone in a way that needs a newer version of the app
- **THEN** this phone says that it can't be changed here before an update, and other meds can be changed as usual

#### Scenario: Reminder of such a med
- **WHEN** a dose of that med comes due on this phone
- **THEN** it rings as this phone last knew it, and an answer counts on all phones

#### Scenario: Edited before hearing of it
- **WHEN** the user edited the med on this phone before it heard of the newer version
- **THEN** the account's med stays as it is, and the edit waits on the phone until the app is updated

#### Scenario: Updated
- **WHEN** the app is updated
- **THEN** the med is read from the account and can be changed again

### Requirement: Phones check for changes by themselves
A signed-in phone SHALL get changes while its app is open or it is ringing, and otherwise about once an hour when Android allows it and there is a connection.

#### Scenario: Phone not in use
- **WHEN** a med is added on one phone, and the other is online but not used for some hours
- **THEN** the other phone rings for the new med without its app having been opened

### Requirement: The later change to a med counts
When the same med is changed on several phones, the change made last SHALL count on all of them, whichever arrives first. Deleting and pausing are changes too.

#### Scenario: Older change arrives later
- **WHEN** the user changes a med on an offline phone, later changes it on another, and the first phone then gets a connection
- **THEN** both phones have the later change

#### Scenario: Changed while its form is open
- **WHEN** a med changes on another phone while the user is editing it on this one
- **THEN** what the user has typed stays, and saving it makes it the latest change

### Requirement: The most recent answer counts
When phones have different answers for the same dose, the one given last SHALL count on all of them, by the UTC time at which the user gave it and whichever arrives first. Of answers given in the same millisecond either may count, but the same one on every phone. Any answer SHALL count over missed.

#### Scenario: Older answer arrives later
- **WHEN** a dose is skipped on an offline phone at 20:05 and taken on another at 20:10, and the first phone then gets a connection
- **THEN** the dose is taken on both

#### Scenario: Skipped last
- **WHEN** a dose is taken on one phone at 20:05, and skipped at 20:10 on an offline phone that still rings
- **THEN** once both have been online, the dose is skipped on both

#### Scenario: Phones in different time zones
- **WHEN** two offline phones in different time zones answer the same dose
- **THEN** the answer that was given later in real time counts, whatever the local times were

#### Scenario: Old phone in a drawer
- **WHEN** a phone without a connection records a dose as missed that was taken on another
- **THEN** once it is online, the dose is taken on both

### Requirement: A new phone starts with what is still to come
A phone that gets an account's meds at sign-in SHALL NOT ring for their doses that were planned before that. It SHALL still show the answers given to them on other phones.

#### Scenario: Evening sign-in
- **WHEN** the user signs in on a new phone at 15:00, with meds planned for 08:00 and 20:00
- **THEN** it doesn't ring for 08:00, shows that dose as it was answered, and rings at 20:00

### Requirement: The user sees if the sync is behind
While signed in, the settings SHALL show when this phone was last up to date with the account, and whether changes are waiting to be sent.

#### Scenario: Offline for a day
- **WHEN** a phone has been offline since yesterday and the user answers a reminder
- **THEN** the settings show yesterday's time, and that changes are waiting to be sent

### Requirement: Only the user's own data is accessible
The account's service SHALL let a signed-in user read and change only their own meds and answers, and SHALL refuse everyone who isn't signed in.

#### Scenario: Another user
- **WHEN** a signed-in user's phone asks for another user's data
- **THEN** the service refuses it

### Requirement: An answer counts from when it was chosen
The time of an answer SHALL be when the user chose it, by the clock of that phone, also if the phone had to be unlocked before the answer was recorded. That time SHALL decide also against an answer from another phone that arrives before the unlocking.

#### Scenario: Skipped elsewhere before the choice
- **WHEN** a dose is skipped on one phone at 20:01, and the user chooses to take it on a locked phone at 20:02 and unlocks that at 20:04
- **THEN** the dose is taken on both, whether the other answer arrives before or after the unlocking

#### Scenario: Skipped elsewhere during the unlocking
- **WHEN** the user chooses to take a dose on a locked phone at 20:02, it is skipped on another phone at 20:03, and the first phone is unlocked at 20:04
- **THEN** the dose is skipped on both, whether the other answer arrives before or after the unlocking
