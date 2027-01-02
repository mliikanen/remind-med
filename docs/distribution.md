# Distributing builds to testers

**Merging a pull request that changes the app publishes it** to the testers through Firebase App Distribution. The pull
request's `release-notes` check shows beforehand what would go out.

## How it works

- `release.yml` runs when the checks finish on `main`, or by hand (*Actions → Release → Run workflow*). It publishes the newest
  commit on `main` whose checks passed, then tags it `dist-v<version>`. One release runs at a time.
- The version comes from git: `versionCode` is the number of commits, `versionName` adds the commit's short ID.
- The notes are the `## Release notes` sections of the pull requests merged since the last release, plus the names of archived
  changes that no such section covers.
- A merge that changes nothing in the app (`scripts/ci/app-changed.sh` decides) publishes nothing. It is recorded with a
  `dist-skip-v*` tag, which the next release deletes. A merge with no notes publishes nothing either.
- A release that failed is not lost: its notes go out with the next one.

## By hand

`scripts/distribute.sh` does the same from this computer. It needs the signing files below and `firebase login`. It opens the
notes in `$EDITOR`, and pushes the tag, so CI knows about it.

`./gradlew :androidApp:assembleProductionRelease` only builds the signed app.

## Shrinking

R8 leaves out the code and resources that a release doesn't use, and renames the rest. Libraries bring their own rules for what it must
keep.

- Unit tests run on code that R8 hasn't touched. Maestro's flows run on the `fake` release, which R8 makes in the same way, so run the
  flows of what a library does when it is added or updated. CI only checks that this release builds.
- The `fake` app has no Firebase, Google sign-in or Gemini. `-PshrinkDebug` shrinks Remind Med Debug in the same way. `maestro/run.sh real`
  tries it on an emulator, and [pixel-checklist.md](pixel-checklist.md) what needs an account or a phone.
- All apps and their unit tests have the released app's versions of the libraries they share, and `checkSameVersions` in `codeQuality`
  fails if they don't.
- Something that R8 broke may only be logged, without a crash: look for `ComponentDiscovery` and `NoSuchMethodException` in logcat.
- To read a crash report, take `mapping` from the release's run in GitHub, which keeps it for 90 days, or build the `dist-v*` tag again. Then:
  `~/Android/Sdk/cmdline-tools/latest/bin/retrace mapping.txt crash.txt`

## Testers

```
firebase appdistribution:testers:add <email> --group-alias testers --project remind-med-e8889
```

## Signing key

`~/.android-keystores/remind-med-release.jks`, with its password in `remind-med.properties` beside it. Neither is in the
repository. **Keep a backup of both**, such as in a password manager: without this key testers can't update the app, only
uninstall it and lose their data. GitHub can't give its copy back.

## One-time setup

Done on 2027-01-01. Kept here to check or repeat it.

- **Firebase:** project `remind-med-e8889` (number 381836074727), the app `com.mikonoma.remindmed`, and the tester group `testers`.
  The app ID and group are in `gradle.properties`.
- **Environment `firebase-deployment`** in GitHub, which only `main` can use. It has the secrets `RELEASE_KEYSTORE_BASE64`,
  `KEYSTORE_PASSWORD` and `GOOGLE_SERVICES_JSON_BASE64` ([firebase.md](firebase.md)), and the variables `WIF_PROVIDER` and `WIF_SERVICE_ACCOUNT`.
- **Upload identity:** the service account `github-app-distributor`, whose only role is Firebase App Distribution Admin. It has no
  key. GitHub signs in as it through Workload Identity Federation, which accepts only this repository's
  `firebase-deployment` runs:

```
P=remind-med-e8889; N=381836074727; R=mliikanen/remind-med; SA=github-app-distributor@$P.iam.gserviceaccount.com
gcloud services enable iam.googleapis.com iamcredentials.googleapis.com sts.googleapis.com firebaseappdistribution.googleapis.com --project $P
gcloud iam service-accounts create github-app-distributor --project $P --display-name "GitHub App Distribution"
gcloud projects add-iam-policy-binding $P --member serviceAccount:$SA --role roles/firebaseappdistro.admin --condition None
gcloud iam workload-identity-pools create github --project $P --location global --display-name GitHub
gcloud iam workload-identity-pools providers create-oidc remind-med --project $P --location global \
  --workload-identity-pool github --issuer-uri https://token.actions.githubusercontent.com \
  --attribute-mapping "google.subject=assertion.sub,attribute.repository=assertion.repository,attribute.environment=assertion.environment" \
  --attribute-condition "assertion.repository == '$R' && assertion.environment == 'firebase-deployment'"
gcloud iam service-accounts add-iam-policy-binding $SA --project $P --role roles/iam.workloadIdentityUser \
  --member "principalSet://iam.googleapis.com/projects/$N/locations/global/workloadIdentityPools/github/attribute.repository/$R"
```

How the app itself uses Firebase is in [firebase.md](firebase.md).
