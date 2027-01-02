# Firebase: the account and its data

Sign-in and sync use Firebase Authentication and Firestore in the project `remind-med-e8889`, on the free plan. Only the `production` app
has them. The `fake` app has `FakeCloud` instead. App Distribution is described in [distribution.md](distribution.md).

## What is stored

`users/{uid}/meds` and `users/{uid}/doses`, and the user's email address in Authentication. The data isn't encrypted by the app: the
project's owner can read it in the console, which the app says before signing in. To delete someone's data, delete both collections and the
user in the console.

## When the data's form changes

Phones with the same account can have different versions of the app. Each document has a `schema`: the form that an app must know to handle
it. An app that doesn't know it shows its own last version of that med, doesn't let the user change it, never replaces it in the account,
and asks for an update. Answers still work. This is in every released version, so a later one can rely on it.

When adding or changing something in `SharedDocuments.kt`:

- **Old data, new app:** the app reads every earlier form for good, with a default for what is missing. Nothing in the account is rewritten
  in bulk: a med gets the new form when it is next edited, and an answer never does.
- **New data, old app:** if an old app would do something wrong by ignoring the change, or the user would lose something when an old app
  saves the med without it, the change needs the next `schema`. Write it only in the documents that use the change, so that old apps keep
  handling the rest. Without it, a change may only be something that can be lost.
- The fields `schema`, `editedAt`, `changedAt` and `deleted` keep their meaning in every form.

One case is left for the version that adds a `schema`: a med edited on an old phone before it could hear of the newer version. That edit
waits on the phone until the app is updated, and may then be the later one. The updated app knows both forms, so it can merge them: the
edit counts, with the account's values for the fields that the old app didn't know. In the phone's database those fields are empty after
the migration, which is how to tell. If the two don't fit together, the account's med counts whole, and the user is told that the edit
wasn't used.

## Access rules

`firestore.rules` lets each user use only their own data. CI tests them, and the app's own use of Firestore with them, in Firebase's
emulators. After changing them:

```
scripts/test-firestore.sh
firebase deploy --only firestore:rules --project remind-med-e8889
```

## One-time setup

Done on 2027-01-02. Kept here to check or repeat it.

- **Database:** `(default)`, in Finland (`europe-north1`). The location can't be changed.
- **Sign-in:** the Google provider, turned on in the console under Authentication.
- **Apps:** `com.mikonoma.remindmed` and `com.mikonoma.remindmed.debug`, each with the SHA-1 and SHA-256 of its signing certificate.
  Google refuses to sign in an app with another certificate. The debug one is this computer's, so a build from another computer needs its own.
- **`androidApp/src/production/google-services.json`** covers both apps. It isn't in the repository: download it from the
  console's project settings. The release gets it from the secret `GOOGLE_SERVICES_JSON_BASE64` of the environment `firebase-deployment`,
  and pull requests are built with a placeholder. Its API key works only for these two apps and certificates, so a new certificate has to be added to the key too (`gcloud services api-keys update`).
- **AI Logic** (Gemini for reading notes): the Gemini Developer API on the free plan, only for signed-in users, with no monitoring.
- **App Check:** both apps with Play Integrity, which asks for device integrity but not that the app comes from Google Play. It works
  without a Google Play Console account. It is enforced for AI Logic only, whose name in the API is `firebaseml.googleapis.com`, so sync
  doesn't depend on it. The debug app passes it on a real phone too, so there is no debug provider, whose token would let any app pass. The
  emulator can't pass it: notes aren't read online there. Use the `fake` app instead.
