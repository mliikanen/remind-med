# Reviewing pull requests

Remind Med is a medication reminder app for recent Pixel phones, used by very few people. Comment only on what is worth fixing before merging.

## Worth a comment

- **Normal use is broken**: a crash, or sign-in, the first start, adding meds, or setting, ringing and answering reminders doesn't work.
- **A reminder is missed or rings wrongly** in a situation that can realistically happen.
- **Data is lost**, on the phone or in the account.
- **Private data is exposed**: meds, notes, photos, keys or tokens in logs, in the repository or sent to a service without the user's choice.
- **The architecture is bent**, see below.

Leave out style and wording, which other checks cover, and rare timing cases that correct themselves at the next sync or reminder. Say how the problem happens, step by step.

## Architecture

- View work uses Kide MVI. A screen has a contract, a `PresentationProcessor` and a `ScreenNavKey`. Comment on code that breaks the pattern:
  - a composable that has logic, changes data itself, or keeps state of its own that belongs in the `ViewState`
  - state that changes in any other way than by the processor handling an intent or something its repositories report
  - a `ViewState` that can be modified in place, or that holds one-time events. Those are side effects
  - a side effect that carries what the screen should show. That is state
  - a processor that knows about composables or views, or screens that change each other's state
- Processors get what they need by their constructor: repositories, never a store, Android's `Context` or anything global. Only activities, receivers and services may look up the `AppGraph`.
- Data goes through repositories. Comment on a processor or composable that uses a store, a database query, Firestore or the network directly, on a repository that passes on their types, and on the same data kept in two places without one being the source. New data sources go behind the repositories.
- Debug tools are kept out of release builds when building, never by a setting in the running app.
- Time comes from functions that are passed in. Tests never change the platform's clock or time zone.

## Promises to the user

- On a locked phone, only snooze works. Marking a med taken or skipped needs the unlock.
- A suggestion from a note or a label is never saved without the user. The language model is the user's choice: there is no default, and the app never changes it.
- A failure is told to the user when it affects them, and never silently ignored.

## Stored and shared data

- A change to the database has a migration, with a test that keeps the old data.
- A change to what is in the account works with phones that have an older app. `docs/firebase.md` says when `schema` has to grow.
- A change in behavior also changes the specs in `openspec/specs`.

## Tests

`docs/test-strategy.md` says which kind of test covers what.

- A new Maestro flow or `adb` script needs a reason: a whole flow from end to end, or something that only the real platform does. Comment on one that a Robolectric or plain unit test could replace.
- Some overlap is fine when a long flow passes through what a lower test covers too.
- Comment on a test that can't fail, such as one that waits for something that is always true, and on a check that is suppressed instead of fixed.
