# Proposal

## Why

Meds and answers are only on one phone: a new phone starts empty, and a second one doesn't know what was already taken. Signing in with Google keeps them in an account, so that changing phones is easy and an alarm handled on one phone ends on the others.

## What Changes

- **Signing in is optional.** Settings get an account section with "Sign in with Google", which an account button in the top bar of both main screens opens. The empty start screen offers it too. Without an account the app works as now, and nothing is sent.
- **Signing in takes along what is on the phone:** its meds, schedules and answers. If both the phone and the account already have meds, the app asks whether to keep both or only the account's, so that a med entered on two phones doesn't ring twice.
- **Every signed-in phone has the same meds**, notes included, and the same answers. If a med was changed or a dose answered on two phones, the later one counts.
- **An answer on one phone ends the alarm on the others.** A phone that rings or has the app open hears of it within seconds. Otherwise it finds out at the next check, about once an hour, or when it rings next.
- **Reminders never wait for the network.** Each phone rings from its own copy, and sends its changes when it is online again.
- **Signing out** stops the reminders on that phone and removes its meds and answers. They stay in the account.

What the user has to know, and the app says before signing in: the data is stored in Google's Firebase, in Finland. Other users can't read it, but the app's developer can.

Not in this change:

- Snoozing on all phones at once. Each phone is snoozed on its own.
- Waking up the other phones at once. That needs a server of our own, and a paid Firebase plan.
- A calendar of past doses (#11). It gets its data from this change.
- Deleting the account and its data in the app. The developer can do it in the Firebase console until then.

## Capabilities

### New Capabilities

- `account`: signing in and out, what happens to the phone's data then, and what the user is told about it.
- `sync`: which data the signed-in phones share, how soon, whose change counts, and how an answer on one ends the alarm on the others.

### Modified Capabilities

None. The reminders' own rules stay as they are, and an answer from another phone is one more place to answer (`reminder-alarm`, "An answer given elsewhere stops the alarm").

## Impact

- **App:** a part of its own for the account and the sync, behind the repositories. The account section in the settings, a button on the empty start screen, and what is still to be sent in the phone's database. The alarm's rules get one addition: taking in what another phone has recorded.
- **New dependencies,** only in the `production` app: Firebase Authentication and Firestore, and Credential Manager for Google's sign-in. WorkManager in both. They make the release 14 MB larger (58 MB, from 44). They also bring permissions that Android grants without asking, such as keeping the phone awake while syncing.
- **Firebase project `remind-med-e8889`:** sign-in with Google is turned on, and a Firestore database is created in Finland (`europe-north1`). **Its location can't be changed later.** The free plan is enough.
- **Repository:** the database's access rules with their tests. `google-services.json` stays out of it, and GitHub has it as a secret for releases.
