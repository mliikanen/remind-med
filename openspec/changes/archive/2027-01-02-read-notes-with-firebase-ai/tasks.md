# Tasks

## 1. Firebase project

- [x] 1.1 Set up AI Logic in `remind-med-e8889` with the Gemini Developer API on the free plan, and allow only signed-in users. Verify: a request without a sign-in is refused
- [x] 1.2 Register both apps for App Check: Play Integrity without demanding Google Play for the release app, and the same for the debug app, which needs no debug token. Verify: a trial build gets a token on the Pixel. If it gets none without a Play Console account, stop and ask the user about reCAPTCHA Enterprise

## 2. Engines that aren't HTTP

- [x] 2.1 Split `Engine` into `HttpEngine` and `DirectEngine`, add `Connection.AppAccount`, and let a reading tell where it was made. Verify: existing `noteparser` tests pass, and the saved results aren't outdated
- [x] 2.2 Keep the earlier service chosen when there are several. Verify: `EngineSettingsTest` for a phone with a key for OpenRouter and nothing saved as chosen, and for one without any
- [x] 2.3 Update `docs/adding-an-engine.md` for the new kind, and with the terms of Gemini and what must change before others use the app

## 3. The Gemini engine

- [x] 3.1 Add `GoogleGemini` with `OnlineModel` and `PhoneModel`. Verify: unit tests without Android for signed in, signed out, offline, busy, timed out, refused answer, only on the phone, and no model on the phone, each also checking that nothing was sent when it mustn't be
- [x] 3.2 Add the Firebase `OnlineModel` with App Check, and map its errors to `FailureKind`. Verify: unit tests of the mapping, and a made-up note read on the Pixel
- [x] 3.3 Add the ML Kit `PhoneModel` with its status and download. Verify: unit tests of the states, and made-up notes read on the Pixel
- [x] 3.4 Keep the debug provider and the page for evals out of release builds. Verify: `checkProductionReleaseContents` looks for them

## 4. Evals

- [x] 4.1 Add the debug-only page that reads the cases on a phone, and score its results with `noteparser:eval`. Verify: the scripted engine's results are scored on the emulator
- [x] 4.2 Ask the user for the phone, run the evals of its model with the made-up notes, save the results and set the verdict by them. The online model's verdict is from OpenRouter. Verify: the test that compares verdicts with results

## 5. Screens

- [x] 5.1 Settings: choosing between the services, stop using, the sign-in for automatic reading, and the download. Verify: `SettingsProcessor` unit tests without Android, and screen tests
- [x] 5.2 Models: the two ways with what they mean, the phone's mistakes once in the description, and a way that isn't possible. Verify: `ModelsProcessor` unit tests without Android, and screen tests
- [x] 5.3 Med form: what is sent and to whom before the first note, and where a note was read. Verify: `MedFormProcessor` unit tests without Android, and a screen test
- [x] 5.4 Add previews for the new states. Verify: their screenshots, which also go in the PR

## 6. The whole

- [x] 6.1 Run the gate, the release build with its contents check, and compare the APK's size with `main`
- [x] 6.2 Run Maestro's `notes` area, as the flow for choosing a service changes, and fix its flows for two services
- [x] 6.3 On the Pixel with Remind Med Debug: both models read made-up notes. Filling in the form online, in flight mode and signed out is in the Pixel checklist (#19)
