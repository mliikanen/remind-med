# Design

## Context

See proposal.md for motivation. The med form edits a `MedDraft`, which Kide keeps when Android ends the process, and saves it through `Reminders.edit`. Names and amounts are in `med.db`, encrypted until the first unlock, in revisions that the schedule names. The release has no network permission, and a build check refuses it.

No engine has been chosen for its quality yet. Gemini Nano read 9 of 26 made-up instructions right with structured output and 12 of 26 with examples, and sometimes turned "when needed" into a daily schedule. So an engine has to prove itself before the app offers it.

## Goals / Non-Goals

**Goals:**
- Adding an engine changes one line of existing code.
- The evals run the code that the app runs, so that they measure what the user gets.
- A wrong answer is refused, or easy to see and undo.

**Non-Goals:**
- Choosing the model in the app. Each engine has one, and changing it takes an app update.
- Hiding a key that ships with the app. There is none: whatever is in an APK can be extracted.
- Proof against made-up eval results (decision 8).

## Decisions

### 1. A module without Android

`:noteparser` is a plain Kotlin library: engines, prompt, checks, evals. `:androidApp` depends on it and never names a single engine.

Why: the evals and tests run on a computer without an emulator, and the boundary keeps Android out. Alternative: a package in the app. Rejected, because the evals would need the app's build.

### 2. An engine only translates

```kotlin
interface Engine {
    val id: String; val name: String; val model: String; val keyHint: KeyHint
    fun request(question: Question, key: ApiKey): HttpRequest
    fun answer(response: HttpResponse): EngineReply   // Text(json, usage) or Failure(kind)
}
```

`Question` is the shared instructions, the note and the JSON schema of the answer. `NoteParser` asks the engine for the request, sends it, and turns the reply into a `Suggestion`. Failures have shared kinds: no connection, key refused, no credit, too many requests, timed out, unreadable, other.

Why: everything that could go wrong differently per engine is in two pure functions, which are tested without a network. A self-hosted engine later is an OpenAI-style one with an address. Alternative: each provider's SDK. Rejected: four large dependencies for one request each, with four ways to fail. Requests go through the JDK's `HttpURLConnection`, which Android also has, so there is no new dependency. HTTPS only, no redirects, so that a key can't follow one elsewhere.

`Engines.all` is the single list. Each entry is `offered` or `candidate`. Settings, keys, the test button, the shared tests and the evals all read it, and the app shows only offered ones.

### 3. The engine reads, the app decides

The answer says only what the note says:

| Field | Values |
|---|---|
| `kind` | `schedule`, `when_needed`, `changes_over_time`, `no_schedule` |
| `name` | As in the note, or null |
| `days` | Every day, weekdays, every N days, or days on and off. Null if not stated |
| `doses` | Either stated times (part of the day or HH:MM, with an amount), or a number of times a day with one amount |
| `forDays` | Or null |

Turning that into times, end dates and a changed draft is pure code in the app (`MedDraft.filledIn(suggestion, today)`), with the values in proposal.md.

Why: in the Nano test the largest group of mistakes was invented times, because the format had no way to say "three times a day, time not stated". Fixed rules are also predictable and testable. Alternative: let the model fill in the draft itself. Rejected, as it would have to make things up.

Times keep their IDs: when the number of times is the same, the existing ones keep theirs in order. Otherwise a time at the same clock time keeps its ID, and the rest are new. So the existing rule that moving a time doesn't ask for a second dose still holds.

### 4. Checks that don't trust the answer

In `NoteParser`, for every engine: it must match the schema; 1 to 12 doses a day; 2 to 365 for intervals and 1 to 365 for cycles; no clock time twice; and each number in an amount and each clock time must be in the note, where words such as "puolikas" and "half" count as their number. If one fails, the whole answer is refused, since a partly right schedule looks more reliable than it is.

These can't catch a misread number of times or "when needed" read as daily. That is what the evals and the user's own check are for.

The note is given to the engine as data, apart from the instructions. Text in a note that tries to steer the model can at most give a wrong suggestion: the answer has no other effect.

### 5. Screens

**Med form** (changed; repositories `Reminders` and `NoteReader`)
- State: the draft gets `note`. New `fillIn`: idle, asking, filled (list of changes, and the draft before), or failed (kind), plus the chosen engine's name or null. Asking isn't kept when the process ends: the form returns to idle, and a request is never repeated by itself.
- Intents: new `FillIn`, `CancelFillIn`, `UndoFillIn`, `OpenSettings`. `Change` ends the possibility to undo.
- Side effects: `Close`, new `ShowSettings`.

**Settings** (new; repository `EngineSettings` and `NoteReader`)
- State: the offered engines, the chosen one, for each whether it has a key and its last four characters, and the test's result.
- Intents: `Choose`, `SaveKey`, `RemoveKey`, `Test`, `Close`. Side effect: `Close`.
- Opened from the top bar of Meds, and from the form when no engine is set up.

`NoteReader` is the repository that joins `EngineSettings` and `NoteParser`, so that no processor sees a key.

The key being typed stays in the text field and isn't in the Kide state, which the debug server can read and which is kept when the process ends. `ApiKey` prints as `***`, so an intent in a log doesn't show it.

### 6. Keys

An AES-GCM key in Android Keystore, which can't be exported, encrypts each API key. The result is in the app's private preferences, which backups and transfers already leave out. `EncryptedSharedPreferences` is deprecated, and this needs little code. A key that can't be decrypted counts as missing.

This protects against an unpacked APK, the public repository and a copied backup. It doesn't protect a rooted phone. `docs/` advises a separate key with a low spending limit.

### 7. Network permission

`INTERNET` moves to the main manifest. `CheckReleaseContents` stops refusing it but still refuses Kide's debug tools, which was its purpose. Unencrypted traffic stays off, as is Android's default.

### 8. Evals

`./gradlew :noteparser:eval --engine=<id> [--model=<a,b>] [--save]` runs each case three times through `NoteParser` with the real engine.

- **Cases** are a JSON file: note, language, expected answer, and whether it is *held out*. They start from the spike's 38, and add typed text, OCR mistakes, text without instructions and text that tries to steer the model. Held-out cases are scored apart and not used while working on the prompt.
- **Each answer is scored** after the checks of decision 4, so that only what would reach the user counts:

| Score | Meaning |
|---|---|
| Right | Everything as expected |
| Gap | Refused, or something left out. The user fills it in |
| Made up | A time, name or length that the note doesn't have |
| Dangerous | Wrong amount, number of doses or days, or a schedule for what has none |

- **The report** compares with the saved results of all engines: scores, time and cost per note.
- **`--save`** writes `evals/results/<engine>.json`: the model, a fingerprint, and every raw reply. The fingerprint is a hash of the request for a fixed note without its key, so it changes with the prompt, schema, model or settings.
- **A unit test in CI**, without a key or a network: an offered engine must have saved results with the current fingerprint, and its saved replies, scored again, must pass the bar. New cases don't make results outdated, or adding one would need every key.

Evals run on a developer's computer only. Keys are in `~/.config/remind-med/eval-keys.properties`, outside the repository. `--cases=<folder>` adds the user's real labels, which are only shown and can't be combined with `--save`.

This catches a forgotten run, not a dishonest one: saved replies could be invented. Raw replies are kept so that a reviewer can read them, and anyone with a key can run the command again. That is accepted.

### 9. Testing without an engine

The `fake` app adds a scripted engine with fixed answers for a few notes and failures, for Maestro and screenshots. It is in `src/fake`, so the real app can't have it. Shared tests run for each entry of `Engines.all` with recorded replies: an answer, a refused key, no credit, too many requests, a refusal, a cut-off answer and nonsense.

## Risks / Trade-offs

- [A believable wrong schedule is saved] → Checks, evals with no dangerous mistakes allowed, changes shown with old values, undo, and saving stays with the user. The note stays beside the schedule to compare with.
- [No engine passes the bar] → Then none is offered, and the note is still useful. The bar is looked at again after the first runs.
- [A provider retires a model] → The form says that the engine can't be used, and an app update changes the model.
- [Providers' terms] → Gemini's free tier can't be used for apps offered in the EEA, so the settings ask for a paid key. Anthropic's API terms say "not for consumer use", which is unclear for a hobby app. Each user agrees to the terms with their own key.
- [Health information leaves the phone] → Only the note, only on request, only to the company the user chose, and the form says so each time.

## Migration Plan

`med.db` gets a `note` column with an empty default. Rolling back to the previous version isn't possible without uninstalling, as with earlier migrations.

## Open Questions

- Which model each engine uses. The evals decide, among each provider's cheaper ones first.
