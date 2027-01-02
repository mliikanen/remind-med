# Tasks

## 1. Firebase

- [x] 1.1 With the user: turn on Google sign-in and create the Firestore database in `europe-north1`, after they confirm the location. Check both with the API, and describe the setup in `docs/firebase.md`.
- [x] 1.2 Register the debug app and the signing certificates of both, add `google-services.json` for `production`, and limit its API key to them. Check that the `fake` app builds without it.
- [x] 1.3 Add the Firebase, Credential Manager and WorkManager libraries; check that the `fake` app has nothing of Firebase except what ML Kit brings, and how much larger the release is.
- [x] 1.4 Write `firestore.rules` with tests against Firebase's emulator: own data, another user's, and signed out. Run them in CI, and deploy the rules once the tests pass.

## 2. Combining phones

- [x] 2.1 Add `editedAt`, the unsent list and the account's state to `alarm.db`, with a migration. Unit tests: migrating keeps everything, a change and its entry are saved together, and nothing is listed without an account.
- [x] 2.2 Add `takeIn` to `ReminderRules`, with unit tests for answers to doses that ring, wait, are missed, and aren't due yet, and for earlier, later and simultaneous answers.
- [x] 2.3 Take meds in through `MedEditor`, with unit tests for a new, changed, paused and deleted med, an older change, and one that can't be read.
- [x] 2.4 Add `Cloud` with `FakeCloud`, and `Sync`, which sends and takes in. Cover each scenario of `sync` that doesn't need Android with tests of two phones, including lost connections and a process that ends halfway.

## 3. The account

- [x] 3.1 Add `Account` with `ScriptedAccount`, and `Accounts` with signing in, the choice of meds, signing out and lost access. Unit tests cover each scenario of `account`.
- [x] 3.2 Extend the settings' contract and processor, with processor tests that run without Android for every state of the account section.
- [x] 3.3 Add the account section, its explanation and its dialogs to the settings, with texts that screen readers read. Cover signing in, choosing and signing out with screen tests.
- [x] 3.4 Offer signing in on the empty start screen, with a processor test and a screen test.
- [x] 3.5 Add previews with `@ScreenshotTest` for the new states; look at the pictures in light and dark.
- [x] 3.6 Show an account button in the top bar of Today and Meds in place of the gear, with a screen test and screenshots.

## 4. On the phone

- [x] 4.1 Add the WorkManager jobs, with tests that a change starts one, that it waits for a connection, and that signing out cancels them.
- [x] 4.2 Listen while the app is visible or the phone rings. Test that the alarm starts first, and that it ends when an answer arrives.
- [x] 4.3 Implement `Cloud` with Firestore, and run the tests of `FakeCloud` on it too, against Firebase's emulator.
- [x] 4.4 Implement `Account` with Credential Manager and Firebase Authentication. Check signing in, cancelling and signing out on the emulator with a real account.
- [x] 4.5 Extend the `recovery` scripts: a signed-in phone restarts, rings before the first unlock, and syncs after it.

## 5. The whole

- [x] 5.1 Add test controls for "the other phone" and the Maestro area `sync`: sign in, an alarm that ends when the other phone answers, a med from the other phone, and sign out. All pass on the emulator.
- [x] 5.2 Add a part to `docs/pixel-checklist.md` with the Pixel and the emulator on one account: both ring and one is answered, an answer given offline, a check while the phone is idle, and a new phone.
- [x] 5.3 Update `docs/test-strategy.md`, the README and `THIRD_PARTY_NOTICES.md`; check that the links in them work.
- [x] 5.4 Run the unit tests, `codeQuality`, the debug build, the release contents check and all Maestro areas. All pass. The account button came after the full Maestro run: after it, only the areas that use it were run again.

## Workflow follow-up

- Archive the change as the last commit of the pull request.
