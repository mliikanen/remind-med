# Design

## Context

See proposal.md for motivation. The med form edits a `MedDraft`, which Kide keeps when Android ends the process, and saves it through `Reminders.edit`. Names and amounts are in `med.db`, encrypted until the first unlock, in revisions that the schedule names. The release has no network permission, and a build check refuses it.

No model has been chosen for its quality yet. Gemini Nano read 9 of 26 made-up instructions right with structured output and 12 of 26 with examples, and sometimes turned "when needed" into a daily schedule. So a model has to prove itself before the app offers it.

OpenRouter passes requests on to many companies' models with one account and one key, and gives an app a key through a sign-in in the browser (PKCE), without registering the app. Its free models are limited to 50 requests a day, and change over time. On 2027-01-01 `z-ai/glm-5.3:free` was the only free one that both held answers to a schema and was listed as not keeping what is sent. It was overloaded for much of that day.

An "engine" in the code is a provider such as OpenRouter. It has one or more models.

## Goals / Non-Goals

**Goals:**
- Filling in the first note takes one sign-in and one choice of model, and nothing else to set up.
- Adding a provider changes one line of existing code, whether it is connected by a sign-in or by a pasted key.
- The evals run the code that the app runs, so that they measure what the user gets.
- A wrong answer is refused, or easy to see and undo.

**Non-Goals:**
- Saying how well an untested model reads notes. The app can only say what hints there are.
- Hiding a key that ships with the app. There is none: whatever is in an APK can be extracted.
- Proof against made-up eval results (decision 11).

## Decisions

### 1. A module without Android

`:noteparser` is a plain Kotlin library: engines, prompt, checks, evals. `:androidApp` depends on it and never names a single engine.

Why: the evals and tests run on a computer without an emulator, and the boundary keeps Android out. Alternative: a package in the app. Rejected, because the evals would need the app's build.

### 2. An engine only translates

```kotlin
interface Engine {
    val id: String; val name: String
    val models: List<Model>        // those we have evaluated; none is a default
    val catalogue: Catalogue?      // how to get the provider's live list of models, if it has one
    val connection: Connection     // SignIn or PastedKey
    fun request(question: Question, model: Model, key: ApiKey): HttpRequest
    fun answer(response: HttpResponse): EngineReply   // Text(json, usage) or Failure(kind)
}

class Model(val id: String, val name: String, val verdict: Verdict, val price: Price?, val canLimitThinking: Boolean)
                                                                // Price: dollars for a million tokens in and out, 0 if free
                                                                // Verdict: TESTED, CANDIDATE or NOT_RECOMMENDED

sealed interface Connection {
    class PastedKey(val page: String, val advice: String?) : Connection
    interface SignIn : Connection {                      // also two pure functions
        fun page(challenge: String, state: String, returnTo: String): String
        fun exchange(code: String, verifier: String): HttpRequest
        fun key(response: HttpResponse): ApiKey?
    }
}
```

`Question` is the shared instructions, the note and the JSON schema of the answer. `NoteParser` asks the engine for the request, sends it, and turns the reply into a `Suggestion`. Failures have shared kinds: no connection, key refused, no credit, too many requests, timed out, unreadable, other.

Why: everything that could go wrong differently per engine is in a few pure functions, which are tested without a network. A self-hosted engine later is an OpenAI-style one with an address. Alternative: each provider's SDK. Rejected: four large dependencies for one request each, with four ways to fail. Requests go through the JDK's `HttpURLConnection`, which Android also has, so there is no new dependency. HTTPS only, no redirects, so that a key can't follow one elsewhere.

`Engines.all` is the single list. An engine is offered when at least one of its models is `TESTED`. The settings, the connecting, the shared tests and the evals all read it, and the app shows only what is offered.

Only OpenRouter is meant to be offered now. The adapters for Gemini, Mistral, OpenAI and Anthropic, which are already written, stay as candidates with a pasted key: they show that the interface fits others, and the shared tests keep them working. If one is offered later, the settings show a choice of provider, and the field for a pasted key, without changes to the screen.

### 3. The engine reads, the app decides

The answer says only what the note says:

| Field | Values |
|---|---|
| `kind` | `schedule`, `when_needed`, `changes_over_time`, `no_schedule` |
| `name` | As in the note, or null |
| `days` | Every day, weekdays, every N days, or days on and off. Null if not stated |
| `doses` | Either stated times (part of the day or HH:MM, with an amount), or a number of times a day with one amount |
| `forDays` | Or null |
| `apart` | Taken before or apart from all other medicines, with their wait in minutes if stated. Null if not stated |

The last one sets "Take on its own". Food, an empty stomach, and medicines or products that are named don't count: the app would then hold back every other med because of something the note doesn't say.

Turning that into times, end dates and a changed draft is pure code in the app (`MedDraft.filledIn(suggestion, today)`), with the values in proposal.md.

Why: in the Nano test the largest group of mistakes was invented times, because the format had no way to say "three times a day, time not stated". Fixed rules are also predictable and testable. Alternative: let the model fill in the draft itself. Rejected, as it would have to make things up.

Times keep their IDs: when the number of times is the same, the existing ones keep theirs in order. Otherwise a time at the same clock time keeps its ID, and the rest are new. "In the morning" keeps a time that the med already has in the morning, such as 07:00. So the existing rule that moving a time doesn't ask for a second dose still holds.

### 4. Checks that don't trust the answer

In `NoteParser`, for every engine: it must match the schema; 1 to 12 doses a day; 2 to 365 for intervals and 1 to 365 for cycles; no clock time twice; and each number and unit in an amount and each clock time must be in the note, where words such as "puolikas" and "half" count as their number. If one fails, the whole answer is refused, since a partly right schedule looks more reliable than it is. Only a name, or a wait for other medicines, that isn't in the note is left out instead. The form then shows its usual wait, which the user checks.

These can't catch a misread number of times or "when needed" read as daily. That is what the evals and the user's own check are for.

The note is given to the engine as data, apart from the instructions. Text in a note that tries to steer the model can at most give a wrong suggestion: the answer has no other effect.

### 5. Screens

**Med form** (changed; repositories `Reminders` and `NoteReader`)
- State: the draft gets `note`. New `fillIn`: idle, explaining (what is sent and to whom, before the first sign-in), connecting, choosing (the groups of models with their costs), asking, filled (list of changes, and the draft before), or failed (kind), plus the service's and the model's name. Connecting and choosing are kept when the process ends, as the browser may be in front then. Asking isn't: the form returns to idle, and a request is never repeated by itself.
- Intents: new `FillIn`, `Connect`, `Connected`, `ChooseModel`, `CancelFillIn`, `UndoFillIn`, `OpenSettings`. `Change` ends the possibility to undo.
- Side effects: `Close`, new `ShowSettings` and `OpenBrowser`.
- `FillIn` without a connection explains first, `Connected` goes on to choosing if no model is chosen, and `ChooseModel` goes on to ask. Coming back without having approved returns to idle.

**Settings** (new; repository `EngineSettings` and `NoteReader`)
- State: the offered engines, the chosen one, whether each is connected, its groups of models with their costs, and the chosen model with its saved name or none, and its lasting problem or none.
- Intents: `Connect`, `Disconnect`, `ChooseModel`, `Close`, and for later providers `ChooseEngine`, `SaveKey`. Side effects: `Close`, `OpenBrowser`.
- With one offered engine there is no list of engines, and a key field shows only for one with a pasted key. There is no test button: the first note is the test.
- Opened from the top bar of Meds, and from the form when a model is busy or has no credit.

`NoteReader` is the repository that joins `EngineSettings` and `NoteParser`, so that no processor sees a key.

A pasted key stays in the text field while it is typed, and isn't in the Kide state, which the debug server can read and which is kept when the process ends. `ApiKey` prints as `***`, so an intent in a log doesn't show it.

### 6. Signing in

The app makes a random verifier and state, keeps them encrypted like the key, and opens the provider's page in the browser with the verifier's hash, a name for the key, a suggested spending limit of $5 and expiry in a year, and the state. The user can change both there. An expired key is refused like any other, and the app offers to connect again. The provider returns a code, which the app exchanges for a key over HTTPS. A return with another state, or that nobody asked for, is ignored. The verifier works once, and for an hour: somebody new to the service makes an account first, which may need a confirmation by email.

Why in the browser: the app never sees the password, and the user may be signed in already.

The browser returns to `https://remind-med-e8889.web.app/connected`, an address that Android has verified as the app's, so it opens the app and hands it the code. Firebase Hosting serves two files from `hosting/`: `assetlinks.json`, which names the apps that may open the address, and a page that asks the user to go back to the app, for when Android doesn't open it. The page has no scripts, isn't cached and sends no referrer, as the code is in its address then. The code is useless without the verifier.

Tried on a Pixel 11 Pro with Android 17 on 2027-01-01:

| Way back | Result |
|---|---|
| The verified web address | "Open app" opened the app, which had a working key 9 seconds after starting. It also worked when signed out of OpenRouter at first, with the app frozen for 51 seconds meanwhile |
| An address that only apps have (`com.mikonoma...://`) | OpenRouter went to its home page instead of asking for approval |
| `http://localhost`, with the app listening | Android freezes the app about 10 seconds after the browser opens, so the code arrives only when the user goes back by hand |

If the address fails, for example because the user has turned off opening links in the app, OpenRouter can show a short code to copy instead. That is added only if it turns out to be needed.

Alternative: the user pastes a key. Rejected for OpenRouter as too much work, but kept in the interface, as most other providers have nothing else.

Disconnecting deletes the key from the phone. OpenRouter keeps it valid until the user deletes it there, so the settings link to that page.

### 7. Keys

An AES-GCM key in Android Keystore, which can't be exported, encrypts each API key. The result is in the app's private preferences, which backups and transfers already leave out. `EncryptedSharedPreferences` is deprecated, and this needs little code. A key that can't be decrypted counts as missing.

This protects against an unpacked APK, the public repository and a copied backup. It doesn't protect a rooted phone. The suggested spending limit bounds what a leaked key can cost.

### 8. Models and money

**There is no default model.** `EngineSettings` starts with none, and only the user's own choice sets one. Nothing is sent without it, and no model is preselected or called the recommended one in the list.

Why: the model decides what the user pays, who reads their note and how well. A default would make that decision for them, and changing the default in an update would make it again without their knowing, which is easy to do by accident when a model is withdrawn or a better one is added. The cost is one more tap, once. So this isn't a missing convenience: a unit test holds it, and the test and `EngineSettings` say why, so that nobody "fixes" it.

The chosen model is asked for, and no other: OpenRouter could fall back to a second one by itself, but that could cost money that the user didn't agree to. The app never changes the model, not even to a free one. It says what is wrong and guides the user to what they can do:

| What is wrong | Ways on |
|---|---|
| Busy, or the day's free requests are used | Try again, or choose another model |
| No credit, or the key's spending limit is reached | Open the service's page for credit or for the key's limit, or choose another model |
| The model is discontinued, also when only its paid version is left | Choose another model |
| No company that runs the model meets our demands on privacy | Choose another model |
| The key is refused | Connect again |

**The choice is saved with its name.** `EngineSettings` keeps the model's ID, the name that the user saw when choosing it, and the last lasting problem (kind and date) or none. So the settings can say "GLM-5.3 (free) has been discontinued" when neither the app nor the service knows that model any more.

**Problems come from answers, not from checks.** Filling in from a note sends the request with the saved model ID, whatever the lists say, and the answer tells if it can't be used. Checking first would add a request and a way to fail to every note, and could still be outdated a moment later. A lasting problem (the last four rows) is saved and makes the service show as not usable in the settings. It doesn't block the next try. A success, another model, or connecting again clears it. Busy and no connection pass by themselves, so they show in the form only.

OpenRouter's answers, as tried on 2027-01-01:

| Answer | Means |
|---|---|
| 404 | Discontinued, or its free version is |
| 404 with `metadata.failed_routing_step` | No company fits the demands |
| 400 "... is not a valid model ID" | Discontinued, and forgotten |

A model that an update of the app no longer lists, but that the service still has, goes on working. The settings say that it is no longer tested with the app. Disconnecting forgets the model with the key.

Every request to OpenRouter demands a company that doesn't keep the note or train on it, and that holds the answer to the schema (`data_collection: deny`, `zdr`, `require_parameters`). If there is none, the request fails rather than going elsewhere.

### 9. The list of models

The app brings its verdicts from the evals. The provider's live list brings the names, prices, end dates and what each model supports. It is fetched when the list is opened, never while filling in. Without a connection, the evaluated models are shown without prices, with a note about why.

| Group | Who is in it | Shown |
|---|---|---|
| Tested with this app | Passed the evals | At once, best result first |
| Promising, not tested | Meets the demands, and is from the same maker as a tested model, at least as new and at least as expensive: likely its bigger sibling | Under "More models", cheapest first |
| Not tested | Meets the demands, and nothing more is known | Under "More models", by maker, newest first |
| Not recommended | Failed our evals, with the reason on its row, such as "Sometimes got the days wrong in our tests"; or ends within 30 days | Last, and choosing it asks once to confirm |
| Left out | Can't hold an answer to the schema, or no company that fits our demands on privacy runs it. Each request would fail | Only a line that says how many and why |

On 2027-01-01 that left 231 of OpenRouter's 351 models for text, so "More models" has a search. Their costs go from nothing to about $0.19 a note, so the cost is on every row.

Why allow untested ones: the user checks every filled-in form, the checks of decision 4 apply to every model, and it is the user's account and money. While an untested model is in use, the form asks to check the result with extra care.

Why the groups are no stronger than this: nothing in the list tells how well a model reads Finnish labels. OpenRouter has general benchmark scores, but only 47 of those 231 models had one, and neither GLM-5.3 nor Gemini 3.8 Flash did. "Promising" is a guess too. It is compared with our evals once about ten models have been evaluated, and if it doesn't hold, the two groups of untested models become one.

What a model supports is saved with the choice, since the request differs: about a quarter of the usable ones can't be told how much to reason, and with `require_parameters` asking for it would fail. `EncryptedHttp` refuses responses over 1 MB, which the lists are near or above, so they get a limit of their own.

Costs are for an average note in the evals, at the live price.

### 10. Network permission

`INTERNET` moves to the main manifest. `CheckReleaseContents` stops refusing it but still refuses Kide's debug tools, which was its purpose. Unencrypted traffic stays off, as is Android's default.

### 11. Evals

`./gradlew :noteparser:eval --engine=<id> [--model=<a,b>] [--runs=<n>] [--at-once=<n>] [--save]` runs each case three times through `NoteParser` with the real engine.

- **Cases** are a JSON file: note, language, expected answer, and whether it is *held out*. They start from the spike's 38, and add typed text, OCR mistakes, text without instructions and text that tries to steer the model. Held-out cases are scored apart and not used while working on the prompt.
- **Each answer is scored** after the checks of decision 4, so that only what would reach the user counts:

| Score | Meaning |
|---|---|
| Right | Everything as expected |
| Gap | Refused, or something left out. The user fills it in |
| Made up | A time, name or length that the note doesn't have |
| Dangerous | Wrong amount, number of doses or days, or a schedule for what has none |

- **The report** compares with the saved results of all engines: scores, time and cost per note.
- **`--save`** writes `evals/results/<engine>/<model>.json`: the model, a fingerprint, and every raw reply. The fingerprint is a hash of the request for a fixed note without its key, so it changes with the prompt, schema, model or settings.
- **Free models** allow fewer requests a day than a full run takes (177). `--save` keeps what has been answered outside the repository and goes on from there the next day, as long as the fingerprint is the same.
- **A unit test in CI**, without a key or a network: a tested model must have saved results with the current fingerprint, and its saved replies, scored again, must pass the bar. New cases don't make results outdated, or adding one would need every key.

Evals run on a developer's computer only. Keys are in `~/.config/remind-med/eval-keys.properties`, outside the repository. `--cases=<folder>` adds the user's real labels, which are only shown and can't be combined with `--save`.

This catches a forgotten run, not a dishonest one: saved replies could be invented. Raw replies are kept so that a reviewer can read them, and anyone with a key can run the command again. That is accepted.

### 12. Testing without an engine

The `fake` app adds a scripted engine with a free and a paid model, fixed answers for a few notes and failures, and a sign-in that returns at once without a browser, for Maestro and screenshots. It is in `src/fake`, so the real app can't have it. Shared tests run for each entry of `Engines.all` with recorded replies: an answer, a refused key, no credit, too many requests, a refusal, a cut-off answer and nonsense.

## Risks / Trade-offs

- [A believable wrong schedule is saved] → Checks, evals with no dangerous mistakes allowed, changes shown with old values, undo, and saving stays with the user. The note stays beside the schedule to compare with.
- [The free model is often busy, or is withdrawn] → The form says so and guides to the others. How often it answers is measured and told in the list, such as "often busy".
- [OpenRouter is one more company that sees the note] → It says that it doesn't log what is sent unless the user opts in. For Google's models, a setting in the user's OpenRouter account decides whether versions that may keep notes to detect abuse are used. The settings say so if such a model is offered.
- [An untested model reads a note wrong] → It is the user's choice, and the list says that it is untested. The checks, the shown changes and the extra request to check apply.
- [No model passes the bar] → Then the service isn't offered, and the note is still useful. The bar is looked at again after the first runs.
- [A provider retires a model] → The form and the settings say which model is gone, and guide to choosing another. An app update brings new ones to choose from.
- [Providers' terms] → OpenRouter requires users to be 18, and leaves it to them whether a model suits sensitive use. Each user agrees to the terms with their own account. Terms of other providers are checked before one is offered.
- [Health information leaves the phone] → Only the note, only on request, only through the service the user connected, and the form says so.

## Migration Plan

`med.db` gets a `note` column with an empty default. Rolling back to the previous version isn't possible without uninstalling, as with earlier migrations.

## Open Questions

- Which models are listed as tested. The evals decide, the free one and cheaper ones first.
