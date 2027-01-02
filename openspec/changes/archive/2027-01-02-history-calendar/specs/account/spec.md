# Spec Delta

## MODIFIED Requirements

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
