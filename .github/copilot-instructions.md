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
- New data sources go behind the repositories.
- Debug tools are kept out of release builds when building, never by a setting in the running app.
- Time comes from functions that are passed in. Tests never change the platform's clock or time zone.

## Tests

`docs/test-strategy.md` says which kind of test covers what.

- A new Maestro flow or `adb` script needs a reason: a whole flow from end to end, or something that only the real platform does. Comment on one that a Robolectric or plain unit test could replace.
- Some overlap is fine when a long flow passes through what a lower test covers too.
