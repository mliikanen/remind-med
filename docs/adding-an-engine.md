# Adding an engine or a model

An engine is a service with language models that read a med's note, such as OpenRouter. Everything about engines is in the `noteparser`
module, and the app shows whatever `Engines.offered` has: the engines with at least one model that has passed our evals.

## A model of an engine that is there already

1. Add it to the engine's `models` as `CANDIDATE`, with the provider's ID and price. If it refuses to be told how much to think, set
   `canLimitThinking = false`.
2. Run the evals with `--save`.
3. Change `CANDIDATE` to `TESTED` if the results pass, which a test checks. If they don't, use `NOT_RECOMMENDED` with its worst
   `Flaw`: the app then shows the model last, says why, and asks before using it. Don't run the evals again until a model happens to pass.

## An engine

1. Write the adapter in `noteparser/src/main/kotlin/com/mikonoma/noteparser/engines/`. It turns a question into the provider's request,
   and the provider's response into the answer's text or a kind of failure. `Mistral.kt` is the shortest example.
   - Use the provider's strict JSON schema output, and turn off any storing of requests.
   - Read the provider's terms: whether an app like this may use the API, and what happens to what is sent.
   - Tell apart a withdrawn model, no credit and a refused key, as the app guides the user on by that.
2. Say how the user connects, in `connection`: `SignIn` if the provider lets any app ask for a key in the browser (OAuth with PKCE, as
   `OpenRouterSignIn` does), or else `PastedKey`, with what the user must know about the key.
3. Add it to `Engines.all`.
4. Save the provider's replies, from its documentation, in `noteparser/src/test/resources/replies/<id>.json`. The shared tests say which
   ones are needed. `./gradlew :noteparser:test` then runs all shared tests for it.
5. Evaluate at least one model, as above.

### One that can't be used over HTTP

Most engines are an `HttpEngine`. One that only has a library for Android is a `DirectEngine`, as `GoogleGemini.kt` is: its rules are in
`noteparser`, where they are tested without Android, and it gets the library's part by its constructor. That part is in
`androidApp/src/production`, with a scripted one in `src/fake`, and `AppGraph` adds the engine to those that are offered. It isn't in
`Engines.all`, and has no saved replies for the shared tests.

Nothing in the app changes for an `HttpEngine`. With more than one engine offered, the settings let the user choose between them.

A sign-in returns to `https://remind-med-e8889.web.app/connected`. Android opens that in the app, because `hosting/` tells it which apps
may have it. Publish changes there with `firebase deploy --only hosting --project remind-med-e8889`.

## Google Gemini's terms

The app uses the Gemini Developer API on its free plan, through Firebase AI Logic. Before anyone but the developer gets the app, this has
to change, or Gemini has to be left out of `noteEngines`:

- In the EEA, Switzerland and the UK, [the terms](https://ai.google.dev/gemini-api/terms) allow only paid services in apps that are offered
  to users.
- They don't allow apps for consumers' private use, nor medical advice. The app only copies what the label says, and the user checks it.
- Google keeps what is sent for a limited time to find misuse. The app says so before the user chooses it.

## There is no default model

Only the user chooses a model, and the app never changes it, not even to a free one or when the model is withdrawn. The model decides
what the user pays, who reads their notes and how well. A default would decide that for them, and changing it in an update would do so
again without their knowing. Instead, the app says what is wrong and what the user can do. `EngineSettingsTest` holds this, so don't
"fix" it there.

## Evals

They show how well a model reads instructions. They call the real model with your key, which costs money, so they never run in CI.

```
./gradlew :noteparser:eval --engine=openrouter --model=openai/gpt-6-luna         # measures, and shows every mistake
./gradlew :noteparser:eval --engine=openrouter --model=<id>,<id>                 # compares models, also ones that aren't listed
./gradlew :noteparser:eval --engine=openrouter --model=<id> --save               # also saves the results of a listed model
./gradlew :noteparser:eval --engine=openrouter --model=<id> --save --at-once=1   # slower, for a model that is often busy
./gradlew :noteparser:eval --engine=openrouter                                   # scores the saved results again, for free
./gradlew :noteparser:eval --engine=openrouter --model=<id> --cases=$HOME/my-labels   # your own cases.json instead
```

If a model stays too busy, `--save` keeps the replies so far. The same command goes on from there, also on another day.

Each note in `noteparser/evals/cases.json` is read three times, by the code that the app uses. Each answer gets a score:

| Score | Meaning |
|---|---|
| Right | Everything as expected |
| Gap | Refused, or something left out. The user fills it in |
| Made up | A time, name or length that the note doesn't have |
| Dangerous | Wrong amount, number of doses or days, or a schedule for what has none |

A model passes with no dangerous answer, and at least 80 % right both of all notes and of the held-out ones. Don't look at the
held-out notes' mistakes while changing the instructions: they show how a model does with notes nobody tuned for.

Prices in `evals/prices.json` are only for the report.

### When results are outdated

Saved results have a fingerprint of the request. Changing the instructions, the answer's format, a model or its settings makes them
outdated, and a test fails until the evals have been run again for each tested model. Adding a case doesn't.

### What they prove

That someone ran the evals with the current request, and that the saved answers pass when scored again. They can't prove that the
answers are real: a person or a program could invent them. Saved answers are kept as they came so that a reviewer can read them, and
anyone with a key can run the command again. Never write or change a file in `evals/results/` by hand.

### Google Gemini

The phone's model can be used only in the app. So a page in the debug app reads the notes, and the evals score its replies as any other's.
The phone must be unlocked:

```
ANDROID_SERIAL=<phone> scripts/eval-on-phone.sh gemini-nano --save
ANDROID_SERIAL=<phone> scripts/eval-on-phone.sh gemini-nano --save --continue   # goes on from the replies that the phone has
```

The online model is evaluated through OpenRouter, as `google/gemini-3.8-flash`, with the same instructions and answer format. Its free
plan allows only 20 requests a day, and the evals need 216. On 2027-01-02 it answered 9 of them through Firebase, all right, in 7 to 15
seconds. To try it again in the same way, sign in on the phone and use `gemini-3.8-flash` without `--save`. Changing the model means
evaluating the new one through OpenRouter first, which a test checks.

"Automatic" is as good as the worse of the two, as it may use either.

The notes are made up. Real labels are health information: keep them outside the repository, and use `--cases`, which never saves.

## Keys

Put them in `~/.config/remind-med/eval-keys.properties`, one line for each engine: `mistral=...`. That is outside the repository, so that
they can't be committed. Make the file readable only by you (`chmod 600`).

For the evals and for the app, use separate keys with a low spending limit, so that each can be removed alone. The app encrypts its keys
with Android Keystore, which protects them in backups and copied files, but not on a rooted phone.
