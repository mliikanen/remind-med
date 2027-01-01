# Tasks

## 1. Notes

- [x] 1.1 Add `note` to `med.db` with a migration, `Med`, `MedDraft` and `MedEditor`; test the migration, saving, and that deleting a med removes its note
- [x] 1.2 Add the note field to the med form, for several lines and kept as entered; processor tests

## 2. The `noteparser` module

- [x] 2.1 Create the module with ktlint and detekt, and add its tests and checks to `codeQuality`, `pr-check.yml` and `docs/change-workflow.md`
- [x] 2.2 Add the answer's format, `Suggestion`, and the checks of design decision 4, with tests for each rule in Finnish and English
- [x] 2.3 Add `Engine`, `Engines.all`, `ApiKey`, the failure kinds and `NoteParser` with its HTTP client; test timeout, cancelling, no redirects and that a key is never printed, against a local server
- [x] 2.4 Write the shared instructions to the engines

## 3. Evals

- [x] 3.1 Write the cases, held-out ones included, and the scoring with tests of its own
- [x] 3.2 Add the `eval` command with its report, `--model`, `--cases` and `--save`
- [x] 3.3 Add the test that an offered engine has current and passing results; check that it fails for an outdated prompt, a missing file and a dangerous reply

## 4. Engines and models

- [x] 4.1 The shared tests that run for every engine
- [x] 4.2 Adapters for Gemini, Mistral, OpenAI and Anthropic with recorded replies; they stay candidates
- [x] 4.3 Adapter for OpenRouter with recorded replies, which demands companies that don't keep notes
- [x] 4.4 Give an engine several models with a cost and a status each, and a connection by sign-in or pasted key; the shared tests cover both, and check the saved results of each tested model
- [x] 4.5 Let `--save` continue an unfinished run on another day; test it
- [x] 4.6 Try the free GLM-5.3: on 2027-01-01 it was too busy for most requests, so it stays untested, and measuring it is left out of this change
- [x] 4.7 Evaluate a few cheap paid models, which needs credit on the developer's account
- [x] 4.8 Read OpenRouter's live lists of models and of private endpoints, and group them by design decision 9; tests with a recorded, shortened list for each group, those left out, and an end date
- [x] 4.9 Ask a model about reasoning only if it supports that; test both requests, and evaluate one model of each kind
- [x] 4.10 Go through the results with the user, and settle the bar, the verdicts, and whether "promising" predicts anything

## 5. Connecting and settings

- [x] 5.1 Try the ways back from the browser with the real sign-in, and choose one; publish the page for it; try it also signed out of OpenRouter, and after the app was frozen
- [x] 5.2 Add the sign-in: verifier, state, the exchange for a key and OpenRouter's part; unit tests for an unexpected, repeated, expired and refused return
- [x] 5.3 Add `EngineSettings` with keys encrypted by Android Keystore; test the repository with a stand-in for the Keystore, including a key that can't be decrypted
- [x] 5.4 Keep the chosen model in `EngineSettings`, starting with none and set only by the user's choice. Add a unit test that no model is chosen after installing, connecting, a failure, an update with other models, or when only one is offered, and that nothing is sent without one. Write the reasoning of design decision 8 in the test and in `EngineSettings`
- [x] 5.5 Save the chosen model's name and the last lasting problem with the choice, set from answers and cleared as in design decision 8; tests for each problem, after a restart, for a model that neither the app nor the service knows, and that a problem doesn't block the next try
- [x] 5.6 Add the list of models to choose from, shared by the form and the settings, with groups, costs, end dates, search and confirming one that isn't recommended; processor tests, including without a connection
- [x] 5.7 Change the settings screen to connecting, the model with its cost, why the service can't be used, and disconnecting, with the choice of engine and the key field only when needed; remove the test button; processor tests, including that no state holds a key
- [x] 5.8 Move `INTERNET` to the main manifest and change `CheckReleaseContents`; check that it still fails with Kide's debug tools in a release

## 6. Filling in the form

- [x] 6.1 Add `MedDraft.filledIn` with the times, end dates, kept IDs and list of changes; tests for each row of the proposal's assumptions
- [x] 6.2 Add `NoteReader` and the form's new intents and states; processor tests for filling in, undo, cancelling, leaving, each failure, and a process that ended while asking
- [x] 6.3 Show the button, progress, what changed, marked times, messages and the way to the settings
- [x] 6.4 Connect from the form the first time, let the user choose a model, and go on to fill it in; processor tests for approving, leaving without choosing, returning without approving, and a process that ended while in the browser
- [x] 6.5 Guide the user on from each failure by the table of design decision 8, and to connecting again when the key is refused; tell a discontinued model, no company that fits and a reached spending limit apart from other failures; adapter and processor tests, including that no failure changes the model
- [x] 6.6 Set "Take on its own" from what the note says of other medicines; tests for the wait, for keeping the user's own setting, and eval cases for when it says so and when it doesn't

## 7. End to end

- [x] 7.1 Add the scripted engine to the `fake` app
- [x] 7.2 Give the scripted engine a sign-in, and a free and a paid model
- [x] 7.3 Change the Maestro area `notes` to the new flow: connecting and choosing a model with the first note, a new med filled in, an existing med changed and undone, "when needed", a busy model, no credit, a discontinued model that the settings also show, choosing a model, and disconnecting
- [x] 7.4 Run every Maestro area
- [x] 7.5 Try OpenRouter for real in the app on the emulator, with the user signing in

## 8. Docs

- [x] 8.1 Write `docs/adding-an-engine.md`: the steps for a provider and for a model, both ways to connect, why there is no default model, the evals, what the results prove and don't, and safe keys
- [x] 8.2 Update `README.md`, `docs/debugging.md` and `docs/test-strategy.md`; add keys and a real label to `docs/pixel-checklist.md`
