# Design

## Context

- `Engine` in `noteparser` is shaped after HTTP: `request` and `answer`, sent by `NoteParser` with a key. The module is plain Kotlin, which the evals run on a computer. Firebase AI Logic and Gemini Nano can be used only through Android libraries, and without a key.
- With one service, `EngineSettings.chosen()` returns it without saving it. With two, whoever uses OpenRouter now would have nothing chosen.
- Gemini Nano was tried on a Pixel 11 Pro: 12 of 26 made-up notes right at best. It invented times and read "when needed" as a daily schedule. It was a different prompt from today's, and an early version of Nano 4.
- Gemini 3.8 Flash passes our evals through OpenRouter. Gemini 3.5 Flash-Lite doesn't (wrong days).
- Since November 2026 Firebase accepts AI Logic requests only with App Check. The app isn't on Google Play.

## Goals / Non-Goals

**Goals:** the checks on an answer, the 30 seconds and the evals are the same as for other engines. Adding an HTTP engine stays as easy as it is.

**Non-Goals:** keeping both ways equally good, and choosing by how hard a note is.

## Decisions

### Online first, the phone when that isn't possible

Automatic reading goes online when the user is signed in, and uses the phone otherwise. Firebase can also do the opposite, `PREFER_ON_DEVICE`. Rejected, as a phone with Nano would then always get the worse answer. An answer that our checks refuse isn't tried again on the phone: a weaker model is more likely to get past the checks by luck than to be right. Online gets 20 of the 30 seconds, so that the phone has time.

### Two libraries, and our own choice between them

Online uses `firebase-ai` and the phone ML Kit's `genai-prompt`, which Firebase's hybrid part uses itself. Alternative: Firebase's `firebase-ai-ondevice` for both. Rejected, because it is experimental, which ML Kit's terms don't allow in production, while `genai-prompt` is stable. It would also hide the reason for falling back, and demand a second definition of the answer's format with a code generator. Our own rule is a few lines, and can be tested without Android.

Nano gets today's instructions, which have examples, and is asked for JSON as text. Its structured output is experimental, and did worse in the trial. Our own checks refuse whatever doesn't fit.

### The two ways are the service's "models"

"Automatic" and "Only on this phone" are two `Model`s of one engine, so they get what models already have: no default, a verdict from the evals, and staying as chosen in updates. The service's description says once that the phone makes more mistakes. The ways don't repeat it or ask for a confirmation, as the user found that clumsy. Alternative: a switch for keeping notes on the phone, next to a model. Rejected, as it would be a second place that decides where notes go. The ID of a way never changes, and Gemini 3.8 Flash behind "Automatic" is a detail of the engine: changing it makes the evals outdated, as for any engine.

Automatic has the worse verdict of its two parts.

### Engines that aren't HTTP

`Engine` keeps what the settings need. `HttpEngine` adds `request` and `answer`, and today's engines become that. `DirectEngine` adds `suspend fun ask(question, model): EngineReply`. `NoteParser` asks either kind, with the same time limit and checks. `Connection.AppAccount` means that there is no key: the service is connected when the user has chosen it and a way of reading. `EngineReply.Text` and `Reading.Read` tell where the note was read, and why not online.

`GoogleGemini` is in `noteparser`, so that its rules are tested without Android and the evals know its models. It gets two small interfaces by its constructor, `OnlineModel` and `PhoneModel`, and whether the user is signed in, from `Accounts`. The `production` flavor implements them with the libraries, and the `fake` one scripts them.

### Keeping the earlier choice

If nothing is saved as chosen, the only service with a key counts as chosen. So an update needs no migration, and someone without any service is asked.

### Who may use it online

- App Check with Play Integrity, set not to demand that the app comes from Google Play, and with device integrity. The debug app passes it on a real phone as well (tried on 2027-01-02), so no build has the debug provider, whose token would let any app pass. The emulator can't pass Play Integrity, so the real app can't read notes online there. Tests and the `fake` app use scripted models and need none.
- Firebase's setting for only signed-in users. So "needs the sign-in" holds on the server too.
- The free plan has no bill to run up. Misuse could only use up the day's requests, and the phone reads notes then.

App Check isn't enforced for Firestore in this change, so sync doesn't depend on it.

### Evals

The engine can't run on a computer, so a debug-only page in the app, which only a connected computer can open, reads `cases.json` with it and saves the replies in the evals' format. `noteparser:eval` scores them as it does others, for the phone's model. The online one is evaluated through OpenRouter as the same model, as the free plan allows only 20 requests a day. Only made-up notes are used. A run that was interrupted goes on from where it was.

Online has to pass for the service to be offered. The phone's model may fail, with its worst flaw as the reason, because the user wants it to be available.

### Screens

- **Settings** (`SettingsProcessor`; `EngineSettings`, `Accounts`, `PhoneModel`): the state gets `phoneModel`: not possible, can be downloaded, downloading with its progress, or ready. New intents: `DownloadModel`. Choosing between services exists. For this one there is "Stop using" instead of the key. Without a sign-in and with automatic chosen, it says that notes are read on the phone and offers signing in, with the intent there is.
- **Models** (`ModelsProcessor`; `EngineSettings`, `PhoneModel`): shows the two ways under "How notes are read", with no search or price list, as the engine has no catalogue. `Choose` takes a way at once, without `Confirm`. A way that isn't possible can't be chosen, and says why. No new side effects.
- **Med form** (`MedFormProcessor`; `NoteReader`): the state of what was filled in gets where it was read. No new intents or side effects.

## Risks / Trade-offs

- [Play Integrity may not work without a Google Play Console account] → It probably does. Firebase supports it for apps only outside Google Play, where it checks the phone and the app's signing certificate, and the API can be [turned on in the Google Cloud console](https://developer.android.com/google/play/integrity/setup). But Firebase's guide goes through the Play Console without saying if that can be skipped. So it is tried first, with a release-signed build installed from a file. The user has decided to go ahead without a Play Console account (2027-01-02). If it fails, the alternative is reCAPTCHA Enterprise, which is in preview.
- [App Check stops working later] → Only reading notes online stops, and automatic reading uses the phone. Installing from App Distribution, sign-in, sync and reminders don't use App Check.
- [Nano's mistakes look right] → The description before choosing, the checks, the highlights, and saying that the phone read it.
- [The terms of the free plan: only paid services for apps offered to users in the EEA, and none for consumer use or medical advice] → Only the developer uses the app. It copies what the label says and the user checks it. Written down in `docs/adding-an-engine.md`, with what must change before others get the app.
- [Google keeps notes for a limited time to find misuse] → Said before choosing. Google doesn't use them to improve its products in the EEA.
- [The app grows] → Measured and told in the PR. #34 shrinks it.
- [Nano works only on recent Pixels, and not on the emulator] → The logic is tested with scripted models, and the real one on the user's phone.

## Migration Plan

The Firebase project is set up before the release: it changes nothing for the current version. Going back to an earlier version leaves the saved choice unread, and OpenRouter works as before.
