# account Specification

## Purpose

Lets the user keep their meds and answers in an account of their own, so that they can change phones, without making an account necessary.

## Requirements

### Requirement: Signing in is optional
Everything except sharing data between phones SHALL work without signing in. Until the user signs in, the system SHALL NOT send meds, schedules, notes or answers to the account's service.

#### Scenario: Never signed in
- **WHEN** the user adds a med and answers its reminders without signing in
- **THEN** everything works as with an account, and none of it is sent to the account's service

### Requirement: Sign in with Google
The top bar of every main screen SHALL have an account button, which shows the Google picture of whoever is signed in, or their initial if there is no picture or it couldn't be fetched yet. It SHALL open the settings with the account first, where the user can sign in with a Google account or see the email address of the one in use. The start screen SHALL also offer signing in while there are no meds and nobody is signed in.

#### Scenario: Account button
- **WHEN** the user taps the account button on Today, Meds or History
- **THEN** the account section is shown, with "Sign in with Google" or the address of the account

#### Scenario: New phone
- **WHEN** the user installs the app on a new phone and signs in from the empty start screen
- **THEN** the account's meds appear, and their reminders ring on this phone from then on

#### Scenario: Cancelled
- **WHEN** the user closes Google's sign-in without choosing an account
- **THEN** nothing changes, and no error is shown

#### Scenario: Sign-in fails
- **WHEN** signing in fails, such as without a connection
- **THEN** the system says why and the user can try again, with the phone's meds as they were

### Requirement: The user knows who can read the data
Where signing in is offered, the system SHALL say that meds, notes and answers will be stored in Google's Firebase, and that the app's developer can read them there.

#### Scenario: Before signing in
- **WHEN** the user opens the account section in the settings or starts signing in from the start screen
- **THEN** this is told before Google's sign-in opens

### Requirement: Signing in keeps what is on the phone
Signing in SHALL add the phone's meds, schedules and answers to the account. Reminders SHALL go on as usual meanwhile.

#### Scenario: First sign-in
- **WHEN** a user with two meds on the phone signs in to an account without meds
- **THEN** both are on the phone as before, and another phone that signs in gets them too

#### Scenario: Reminder during the sign-in
- **WHEN** a reminder is ringing or snoozed while the user signs in
- **THEN** it continues, and can be answered

### Requirement: Meds in both places are the user's choice
When both the phone and the account have meds at sign-in, the system SHALL list them and ask whether to keep both or only the account's. Until the user chooses, nothing SHALL be changed or sent. Cancelling SHALL end the sign-in.

#### Scenario: Keep both
- **WHEN** the user chooses to keep both
- **THEN** the phone and the account have all of the meds

#### Scenario: Only the account's
- **WHEN** the user chooses the account's meds
- **THEN** the phone's own meds and their answers are removed from it, and it has the account's

#### Scenario: App closed before choosing
- **WHEN** the app is closed while it asks, and opened again
- **THEN** it asks again, and reminders of the phone's own meds ring meanwhile

#### Scenario: The account has something newer
- **WHEN** the phone has meds, and the account has something that only a newer version of the app can read
- **THEN** signing in ends, the system asks to update the app, and nothing is mixed

### Requirement: Signing out clears the phone
Signing out SHALL end any ringing, cancel all reminders, and remove the meds, notes and answers from the phone, after the user confirms it. The account SHALL keep them.

#### Scenario: Sign out and back in
- **WHEN** the user signs out and signs in again
- **THEN** nothing rings in between, and afterwards the meds and answers are back

#### Scenario: Cancelled
- **WHEN** the user doesn't confirm signing out
- **THEN** everything stays as it was

### Requirement: Unsent changes aren't lost silently
If changes haven't reached the account when the user signs out, the system SHALL try to send them first. If that fails, it SHALL say that they would be lost and let the user cancel.

#### Scenario: Signing out offline
- **WHEN** the user answered a reminder offline and signs out while still offline
- **THEN** the system warns that changes on this phone haven't been saved to the account, and the user can stay signed in

### Requirement: Losing access doesn't stop reminders
If the account can't be used any more, such as after it was disabled, the system SHALL keep the phone's meds and reminders, and SHALL say in the settings that the user needs to sign in again.

#### Scenario: Access withdrawn
- **WHEN** the account's service refuses this phone's sign-in
- **THEN** reminders go on, and the settings ask the user to sign in again

#### Scenario: Signed in again
- **WHEN** the user then signs in with the same account
- **THEN** changes made meanwhile are sent, without asking which meds to keep
