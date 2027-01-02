# Firebase: the account and its data

Sign-in and sync use Firebase Authentication and Firestore in the project `remind-med-e8889`, on the free plan. Only the `production` app
has them. The `fake` app has `FakeCloud` instead. App Distribution is described in [distribution.md](distribution.md).

## What is stored

`users/{uid}/meds` and `users/{uid}/doses`, and the user's email address in Authentication. The data isn't encrypted by the app: the
project's owner can read it in the console, which the app says before signing in. To delete someone's data, delete both collections and the
user in the console.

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
