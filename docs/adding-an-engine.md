# Adding an engine

An engine is a language model that reads a med's note. Everything about engines is in the `noteparser` module, and the app shows
whatever `Engines.offered` has.

## Steps

1. Write the adapter in `noteparser/src/main/kotlin/com/mikonoma/noteparser/engines/`. It turns a question into the provider's request,
   and the provider's response into the answer's text or a kind of failure. `Mistral.kt` is the shortest example.
   - Use the provider's strict JSON schema output, and turn off any storing of requests.
   - Read the provider's terms: whether an app like this may use the API, and what happens to what is sent. Put what the user must know
     about the key in `keyHint`.
2. Add a line to `Engines.all`, as `CANDIDATE`.
3. Save the provider's replies, from its documentation, in `noteparser/src/test/resources/replies/<id>.json`. The shared tests say which
   ones are needed: an answer, a refused key, no credit, too many requests, a refusal and a cut-off answer.
   `./gradlew :noteparser:test` then runs all shared tests for it.
4. Run the evals, and save the results of the model you choose.
5. Change `CANDIDATE` to `OFFERED`. A test fails if the saved results don't pass.

Nothing in the app changes.

## Evals

They show how well an engine reads instructions. They call the real engine with your key, which costs money, so they never run in CI.

```
./gradlew :noteparser:eval --engine=mistral                                  # measures, and shows every mistake
./gradlew :noteparser:eval --engine=mistral --model=mistral-small-2603,mistral-large-4-0   # compares models
./gradlew :noteparser:eval --engine=openrouter --runs=1 --at-once=1           # fewer and slower, for a free plan
./gradlew :noteparser:eval --engine=mistral --save                           # also saves the results, for step 5
./gradlew :noteparser:eval --engine=mistral --cases=$HOME/my-labels          # your own cases.json instead
```

Each note in `noteparser/evals/cases.json` is read three times, by the code that the app uses. Each answer gets a score:

| Score | Meaning |
|---|---|
| Right | Everything as expected |
| Gap | Refused, or something left out. The user fills it in |
| Made up | A time, name or length that the note doesn't have |
| Dangerous | Wrong amount, number of doses or days, or a schedule for what has none |

An engine passes with no dangerous answer, and at least 80 % right both of all notes and of the held-out ones. Don't look at the
held-out notes' mistakes while changing the instructions: they show how an engine does with notes nobody tuned for.

Prices in `evals/prices.json` are only for the report.

### When results are outdated

Saved results have a fingerprint of the request. Changing the instructions, the answer's format, a model or its settings makes them
outdated, and a test fails until the evals have been run again for each offered engine. Adding a case doesn't.

### What they prove

That someone ran the evals with the current request, and that the saved answers pass when scored again. They can't prove that the
answers are real: a person or a program could invent them. Saved answers are kept as they came so that a reviewer can read them, and
anyone with a key can run the command again. Never write or change a file in `evals/results/` by hand.

The notes are made up. Real labels are health information: keep them outside the repository, and use `--cases`, which never saves.

## Keys

Put them in `~/.config/remind-med/eval-keys.properties`, one line for each engine: `mistral=...`. That is outside the repository, so that
they can't be committed. Make the file readable only by you (`chmod 600`).

For the evals and for the app, use separate keys with a low spending limit, so that each can be removed alone. The app encrypts its keys
with Android Keystore, which protects them in backups and copied files, but not on a rooted phone.
