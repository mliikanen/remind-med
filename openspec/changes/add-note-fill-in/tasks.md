# Tasks

## 1. Notes

- [ ] 1.1 Add `note` to `med.db` with a migration, `Med`, `MedDraft` and `MedEditor`; test the migration, saving, and that deleting a med removes its note
- [ ] 1.2 Add the note field to the med form, for several lines and kept as entered; processor tests

## 2. The `noteparser` module

- [ ] 2.1 Create the module with ktlint and detekt, and add its tests and checks to `codeQuality`, `pr-check.yml` and `docs/change-workflow.md`
- [ ] 2.2 Add the answer's format, `Suggestion`, and the checks of design decision 4, with tests for each rule in Finnish and English
- [ ] 2.3 Add `Engine`, `Engines.all`, `ApiKey`, the failure kinds and `NoteParser` with its HTTP client; test timeout, cancelling, no redirects and that a key is never printed, against a local server
- [ ] 2.4 Write the shared instructions to the engines

## 3. Evals

- [ ] 3.1 Write the cases, held-out ones included, and the scoring with tests of its own
- [ ] 3.2 Add the `eval` command with its report, `--model`, `--cases` and `--save`
- [ ] 3.3 Add the test that an offered engine has current and passing results; check that it fails for an outdated prompt, a missing file and a dangerous reply

## 4. Engines

Each: adapter, recorded replies for the shared tests, evals of its cheaper models first, saved results, and offered only if it passes. An engine without a key to test it with stays a candidate.

- [ ] 4.1 The shared tests that run for every engine
- [ ] 4.2 Anthropic
- [ ] 4.3 OpenAI
- [ ] 4.4 Gemini
- [ ] 4.5 Mistral
- [ ] 4.6 Go through the results with the user, and settle the bar and the models

## 5. Settings

- [ ] 5.1 Add `EngineSettings` with keys encrypted by Android Keystore; test the repository with a stand-in for the Keystore, including a key that can't be decrypted
- [ ] 5.2 Add the settings screen with its processor and navigation key, opened from Meds; processor tests, including that no state holds a key
- [ ] 5.3 Add the test button and the texts about cost, sending and the kind of key
- [ ] 5.4 Move `INTERNET` to the main manifest and change `CheckReleaseContents`; check that it still fails with Kide's debug tools in a release

## 6. Filling in the form

- [ ] 6.1 Add `MedDraft.filledIn` with the times, end dates, kept IDs and list of changes; tests for each row of the proposal's assumptions
- [ ] 6.2 Add `NoteReader` and the form's new intents and states; processor tests for filling in, undo, cancelling, leaving, each failure, and a process that ended while asking
- [ ] 6.3 Show the button, progress, what changed, marked times, messages and the way to the settings

## 7. End to end

- [ ] 7.1 Add the scripted engine to the `fake` app
- [ ] 7.2 Add the Maestro area `notes`: a note kept as written, a new med filled in, an existing med changed and undone, "when needed", a failure, and setting up an engine
- [ ] 7.3 Run every Maestro area
- [ ] 7.4 Try an offered engine for real in the app on the emulator, with the user's key entered by the user

## 8. Docs

- [ ] 8.1 Write `docs/adding-an-engine.md`: the steps, the evals, what the results prove and don't, and safe keys
- [ ] 8.2 Update `README.md`, `docs/debugging.md` and `docs/test-strategy.md`; add keys and a real label to `docs/pixel-checklist.md`
