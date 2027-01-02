#!/usr/bin/env bash
# Tests firestore.rules, and the app's use of Firestore, in Firebase's emulators, which need Java. A demo- project never touches the real one.
set -euo pipefail
cd "$(dirname "$0")/.."
# Built first, so that the emulators don't wait for it.
./gradlew -q :androidApp:compileProductionDebugUnitTestKotlin
# CI gives its own command. Split into words on purpose.
# shellcheck disable=SC2086
${FIREBASE:-firebase} emulators:exec --only auth,firestore --project demo-remind-med \
  'node --test scripts/firestore-rules.emulator.mjs && ./gradlew :androidApp:testProductionDebugUnitTest --rerun --tests "*FirestoreCloudTest*" --tests "*FirebaseGeminiTest*"'
