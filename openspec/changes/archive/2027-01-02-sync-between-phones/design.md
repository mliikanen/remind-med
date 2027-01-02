# Design

## Context

See `proposal.md` for the motivation. What shapes the approach:

- The phone's own databases are what reminders ring from. `alarm.db` (schedules, doses) is readable before the first unlock, and `med.db` (names, amounts, notes) only after it. All changes go through `ReminderEngine`, which saves, schedules the alarm, and then rings or goes quiet.
- A dose's ID is its med and its planned local time, so every phone gives the same dose the same ID. Sound, notification and ringing screen follow the engine's state, so an answer that arrives from elsewhere already ends them.
- The Firebase project has app distribution and hosting only. It has no database, no sign-in method and no `google-services.json` yet.
- Two choices were made by the user when planning: data isn't encrypted before sending, and a snooze stays on its own phone.

## Goals / Non-Goals

**Goals:**

- The alarm's path has no step that waits for the account, the network or Firebase.
- The rules for combining phones are plain Kotlin, tested with two phones in one unit test.
- Firebase is behind two small interfaces, and only in the `production` flavor.

**Non-Goals:** hearing of changes at once on a phone that is asleep, several users in one app, sharing meds with another person, platforms other than Android.

## Decisions

### 1. The phone's databases stay the source, and the account is a meeting place

Screens and alarms read only the phone's databases, as now. `Sync` sends what changed here and takes in what changed elsewhere, through `ReminderEngine` and `MedStore`.

*Alternative:* reading from Firestore with its offline cache. It can't be read before the first unlock, and would put a library between an alarm and its data.

### 2. Firestore, with one document for each med and each dose

`users/{uid}/meds/{med}`: name, note, amounts, times, days, start, end, pause, wait, revision, `editedAt`, `changedAt`. A deleted med keeps only `deleted`, `editedAt` and `changedAt`, so that phones that were offline learn of it.

`users/{uid}/doses/{med}_{planned}`: name and amount as they were, when it rang, wait, `answer`, `answeredAt` (UTC, in milliseconds), `changedAt`. A missed dose has no answer. It is sent for the calendar (#11).

`changedAt` is the server's time. Each phone remembers the newest it has seen, of meds and of doses, and asks only for later ones, with a minute of overlap. An hourly check of everything could use up the free plan's 50,000 reads a day with two phones and many meds.

*Alternatives:* Realtime Database could do this too, without a daily limit on reads, but its only European location is Belgium, and separate documents with their own rules and queries fit this data better. A single document for everything would make every two changes a conflict.

### 3. Combining needs no questions

- **Meds:** the whole med with the later `editedAt` counts. Sending is a Firestore transaction that writes only if the account's `editedAt` is earlier. A new edit gets a time later than the version it replaces, so a phone whose clock is ahead can't block the others.
- **Doses:** the answer with the later `answeredAt` counts, as the user decided. It is the moment the user answered, not when it was sent. Sending is a transaction like that of meds. When the times are equal, the account's answer stays and every phone takes it, so they all end up with the same one.
- **Missed** is only each phone's own conclusion. It never ends a ringing dose on another phone.

`ReminderRules` gets one addition, `takeIn(answers)`: it sets answers also on doses that are missed, answered earlier or not yet due here. A phone in another time zone may have taken them already. Meds are taken in like an edit on this phone, except that they keep their revision and `editedAt`. If the med was deleted or paused, its ringing dose ends as missed, not as skipped: the answer is for the other phone to tell.

Each round takes in doses before meds, in one change of the state. Otherwise a dose that was taken elsewhere could ring for a moment.

### 4. A list of what is unsent, in `alarm.db`

A new table names the meds and doses that wait to be sent, and `schedule` gets `editedAt`. `AlarmStore.save` writes both in the same transaction as the change, so no change is lost if the process ends. An entry is removed when the server has confirmed it. Sending twice gives the same result.

The same database holds the account's ID, when this phone signed in, and the newest `changedAt` seen. Without an account nothing is listed. Signing in lists everything that is on the phone.

Firestore's own disk cache is turned off. Then there is one queue instead of two, and no second copy of the data to remove when signing out.

### 5. When a phone syncs

- **After each change:** a WorkManager job that needs a connection, expedited so that it also runs right after the ringing screen closes. It survives restarts.
- **About once an hour:** the same job, periodically.
- **While the app is visible or the phone rings:** a Firestore listener, started by `MainActivity` and `RingingService`. The alarm starts first, and the listener only afterwards. Meds and doses arrive separately, so the newest `changedAt` is only remembered after a full round of both.

A phone whose reminder is paused or snoozed doesn't listen. So it may ring for a few seconds again before it hears that the dose was answered.

*Alternative:* Firebase Cloud Messaging reaches sleeping phones at once. Sending needs a server, such as Cloud Functions, which need the paid plan. It could be added later without changing the rest.

### 6. Nothing of this runs before the first unlock

WorkManager and Firebase keep their files in storage that is encrypted until then. `Sync` is created when `med.db` opens, and everything else sees only whether it is there. Changes made before that are in the unsent list. Firebase's and WorkManager's automatic start through content providers is checked on a locked, restarted emulator.

### 7. Signing in

`Account` has the signed-in user as a flow, `signIn(activity)` and `signOut()`. In `production` it uses Credential Manager's "Sign in with Google" button flow and Firebase Authentication, as driving-log does. In `fake` it is `ScriptedAccount`.

After Google's sign-in, `Sync` looks at the account's meds before anything is sent or changed:

| Phone | Account | What happens |
|---|---|---|
| any | no meds | the phone's are sent |
| no meds | meds | the account's are taken in |
| meds | the same meds, signed in before | changes are combined |
| meds | others | the user chooses (`account`, "Meds in both places are the user's choice") |

The open question is saved, so it is asked again after a restart. Until then `Sync` does nothing.

On a phone that signs in, the times of the account's meds count from that moment: `effectiveFrom` is at least the time of the sign-in. Nothing planned before it comes due, with the rule that edits already use.

### 8. Signing out

Send what is unsent, for at most 10 seconds. If some remains, warn. Then cancel the sync jobs, clear both databases with `cancelAll()` and its counterpart for `med.db`, and sign out of Firebase. The data goes first: if the process ends in between, the user is still signed in, and the next sync brings the meds back. The OpenRouter connection stays, as it isn't the account's.

If Firebase refuses the sign-in, only the sync stops (`account`, "Losing access doesn't stop reminders"). Only the user's own sign-out clears anything.

### 9. Access rules and keys

`firestore.rules` lets a signed-in user read and write under their own `users/{uid}`, and nothing else. They are in the repository and are tested against Firebase's emulator in CI. They are deployed by hand, like the hosting.

`google-services.json` stays out of the repository, as in driving-log. Pull requests are built with a placeholder, and the release gets the real one from a secret in GitHub. It is also in every installed app, so it isn't what protects the data: the rules are. Its API key is limited to this app's packages and signing certificates.

The project's owner can read everything in the console. The app says so before signing in. Encrypting on the phone was rejected by the user: every new phone would need a recovery code, and losing it would lose the data.

### 10. Screens

| Screen | State | Intents | Side effects | Repository |
|---|---|---|---|---|
| Settings | `account`: unknown, signed out, signing in, choosing (both lists of names), signed in (email, last up to date, whether changes are waiting, whether to sign in again or to update the app, whether changes would be lost), each with what went wrong; `isSigningOut` | `SignIn`, `KeepBoth`, `KeepAccounts`, `AskAgain`, `CancelSignIn`, `SignOut`, `ConfirmSignOut`, `CancelSignOut` | `AskGoogle` | `Accounts` |
| Today | `account`, for the account button and for the offer to sign in when there are no meds | `OpenAccount` | `ShowAccount` | `Accounts` |
| Meds | `account`, for the account button | `OpenSettings` | `ShowSettings` | `Accounts` |

`Accounts` joins `Account` and `Sync` for the processors. The account button replaces the settings' gear, as in Google's apps: one button for both, always in the same place. The picture is fetched from Google once, kept in the app's cache and deleted at sign-out. Until it is there, the button shows the initial. It and the start screen's offer open the account section, so that the explanation and the choice exist only once. `AskGoogle` is a side effect because Google's sign-in needs the activity. `Accounts` takes its result, and the screen sees only the new state, as it does when it is recreated meanwhile. Google's token never reaches an intent or a state, which Kide's debug tools show.

### 11. Testing

- **Two phones in one test:** two `TestApp`s with one `FakeCloud`, each with its own clock and connection. They cover the scenarios of `sync` without Android.
- **The `fake` app** has `ScriptedAccount` and a `FakeCloud` in the process. Test controls let "the other phone" answer, add and change meds, so Maestro can check that an alarm ends.
- **Firestore's side** of the interface runs against Firebase's emulators with the real rules, in the same tests as `FakeCloud`. Google's own sign-in is checked by hand on the Pixel, with the emulator as the second phone.

## Risks / Trade-offs

- [Two phones ring at the same time for a dose, until one is answered] → Intended: neither can know whether the other is heard.
- [A phone that was asleep rings for a dose that was taken elsewhere minutes ago] → It stops within seconds of getting a connection. Accepted by the user as best effort.
- [Android delays the hourly check of an app that is rarely opened] → The reminders known so far ring anyway. The settings show when the phone was last up to date.
- [A phone's clock is wrong, so an older edit or answer counts] → Only if the same med was edited, or the same dose answered, on two phones between syncs.
- [A dose was taken on one phone, and then skipped on an offline one because it was already taken] → It counts as skipped. Accepted by the user: the most recent answer counts.
- [A newer app version saves something an older one can't read] → The older one leaves that med as it is, and the settings ask to update the app.
- [The free plan's daily limit is reached, by many users or by misuse of the key] → Sync stops until the next day, reminders go on, and nothing is charged, as no billing is connected.
- [Health data on a server] → Rules with tests, no analytics, location in Finland, and a clear text before signing in.
- [A larger app] → 14 MB more (58 MB). Shrinking the release's code (R8) would take much of it back, and is a change of its own.
- [Firebase slows the app's start or an alarm] → It is created only after the alarm has been brought up to date, off the main thread.

## Migration Plan

1. Turn on Google sign-in and create the database in `europe-north1`. The user confirms the location, as it is permanent.
2. Deploy the access rules before the release that uses them.
3. `alarm.db` is migrated with new columns and tables. Nothing changes for a user who doesn't sign in.

To go back, release a version without the account section. Each phone still has all its data.
