# Remind Med

An Android app that reminds you to take your meds, reliably. Specs and planned changes are in `openspec/`.

## Commands

| Command | What it does |
|---|---|
| `./gradlew assembleDebug` | Builds the `production` and `fake` apps |
| `./gradlew testFakeDebugUnitTest :noteparser:test` | Unit tests |
| `./gradlew :noteparser:eval --engine=<id> --model=<id>` | Measures how well a language model reads notes, with your own key (`docs/adding-an-engine.md`) |
| `./gradlew codeQuality` | ktlint, detekt and Android lint. `./gradlew ktlintFormat` fixes formatting |
| `scripts/test-firestore.sh` | Tests the account's access rules and the app's use of Firestore in Firebase's emulators (`docs/firebase.md`) |
| `scripts/validate-specs.sh` | Validates specs and changes |
| `scripts/update-med-register.py` | Updates the medicine register that the app has with it (`docs/med-register.md`) |
| `maestro/run.sh <area>...` or `--all` | Maestro flows on a running emulator. They clear the app's data |

`production` is the real app. `fake` is the same app plus test controls, and is what Maestro uses. Each can be
installed beside the released app, with data of its own:

| App | Application ID | Name on the phone | Icon |
|---|---|---|---|
| Released | `com.mikonoma.remindmed` | Remind Med | Green |
| `production`, debug | `com.mikonoma.remindmed.debug` | Remind Med Debug | Orange |
| `fake`, release | `com.mikonoma.remindmed.fake` | Remind Med Fake | Purple |
| `fake`, debug | `com.mikonoma.remindmed.fake.debug` | Remind Med Fake Debug | Purple |

Maestro's flows need an emulator with the `fake` release, which is signed with the debug key:

```
maestro/emulator.sh                          # makes the emulator the first time, and stays running
./gradlew :androidApp:installFakeRelease     # in another terminal
maestro/run.sh --all
```

One flow runs on the real app, shrunk like the release. It scans a label with the emulator's camera, and opens Google's sign-in without
signing in:

```
cp -n .github/ci/google-services.placeholder.json androidApp/src/production/google-services.json   # unless you have the real one
./gradlew :androidApp:installProductionDebug -PshrinkDebug
maestro/run.sh real
```

## Changes and releases

Every change goes through a pull request (`docs/change-workflow.md`). Merging one that changes the app publishes it to the
testers (`docs/distribution.md`).

See also `docs/test-strategy.md`, `docs/adding-an-engine.md`, `docs/debugging.md`, `docs/dependency-updates.md`, `docs/firebase.md`, `docs/med-register.md` and `docs/pixel-checklist.md`. Licensed under the Apache License 2.0 (`LICENSE`).
