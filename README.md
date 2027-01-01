# Remind Med

An Android app that reminds you to take your meds, reliably. Specs and planned changes are in `openspec/`.

## Commands

| Command | What it does |
|---|---|
| `./gradlew assembleDebug` | Builds the `production` and `fake` apps |
| `./gradlew testFakeDebugUnitTest :noteparser:test` | Unit tests |
| `./gradlew :noteparser:eval --engine=<id>` | Measures how well a language model reads notes, with your own key (`docs/adding-an-engine.md`) |
| `./gradlew codeQuality` | ktlint, detekt and Android lint. `./gradlew ktlintFormat` fixes formatting |
| `scripts/validate-specs.sh` | Validates specs and changes |
| `maestro/run.sh <area>...` or `--all` | Maestro flows on a running emulator. They clear the app's data |

`production` is the real app. `fake` is the same app plus test controls, and is what Maestro uses. Both have the same
application ID, so installing one replaces the other.

Before running Maestro, install the `fake` app on an emulator:

```
./gradlew :androidApp:installFakeDebug
```

## Changes and releases

Every change goes through a pull request (`docs/change-workflow.md`). Merging one that changes the app publishes it to the
testers (`docs/distribution.md`).

See also `docs/test-strategy.md`, `docs/adding-an-engine.md`, `docs/debugging.md` and `docs/pixel-checklist.md`. Licensed under the Apache License 2.0 (`LICENSE`).
