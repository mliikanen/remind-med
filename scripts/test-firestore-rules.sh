#!/usr/bin/env bash
# Tests firestore.rules in Firebase's emulator, which needs Java. A demo- project never touches the real one.
set -euo pipefail
cd "$(dirname "$0")/.."
firebase emulators:exec --only firestore --project demo-remind-med 'node --test scripts/firestore-rules.emulator.mjs'
