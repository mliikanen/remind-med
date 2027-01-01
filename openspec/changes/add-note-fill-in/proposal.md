# Proposal

## Why

Setting up a med means turning the pharmacy's instructions into times, days and amounts by hand, and the instructions themselves are kept nowhere. The user wants to keep them with the med, and to have the form filled in from them.

## What Changes

- Each med can have a **note**, kept exactly as written. It is for the pharmacy's instructions, or anything the user types.
- A **Fill in from note** button in the med form sends the note to a language model and fills in the form with what the note says. It works for a new med and for an existing one.
- The user sees what was filled in, can undo it in one step, and saves as before. Nothing is saved on its own.
- Anything the note doesn't say stays as it was or is marked for the user to check. The app says so when it can't set up what the note describes, such as a med taken only when needed.
- New **settings** screen: choose the engine (Gemini, Mistral, OpenAI or Anthropic), enter an API key for it, and test it. It is off until the user sets it up.
- The app gets network access, used only for this. **Reminders and everything else keep working offline.**
- For developers: adding an engine takes one new file and one line, and a command measures how well an engine reads instructions before the app offers it.

**Out of scope, each a later change:**
- Scanning the sticker and the packaging with the camera. It will put text in the same note and use the same button.
- Signing in to an engine instead of entering a key, self-hosted engines, and a chat for describing meds.
- Adding over-the-counter meds by the barcode on the pack.
- Reminders or logging for meds taken when needed, and amounts that change over time.
- On-device models. Gemini Nano was tried on a Pixel 11 Pro and misread most instructions.

### Assumptions to confirm

| Assumption | Value |
|---|---|
| Times for words | Morning 08:00, noon 12:00, afternoon 16:00, evening 20:00, bedtime 22:00 |
| Only a number of times a day | 1: 08:00. 2: 08:00, 20:00. 3: 08:00, 14:00, 20:00. 4: 08:00, 12:00, 16:00, 20:00. More: spread evenly from 08:00 to 22:00 |
| Existing med, same number of times | Its times are kept unless the note names others, and only the amounts change |
| Name | Filled in only if the note has it and the name is empty |
| "For 10 days" | Sets the end date, counted from the start date, or from today if the med started earlier |
| Where the note shows | In the med form only, not in reminders |
| An engine is offered when | It makes no dangerous mistake in the evals, and reads at least 80 % of the instructions fully right. Decided again after the first runs |

## Capabilities

### New Capabilities

- `note-fill-in`: filling in the med form from its note, what the user sees of it, and what happens when it can't be done.
- `engine-settings`: choosing an engine, and entering, testing and protecting its API key.

### Modified Capabilities

- `med-schedules`: a med can have a note.

## Impact

- New Gradle module `noteparser` without Android: the engines, the shared instructions to them, the checks on their answers, and the evals.
- `med.db` gets a migration, since testers have the previous version.
- The release gets the `INTERNET` permission. The build check that refused it keeps refusing Kide's debug tools.
- CI and `codeQuality` cover the new module. New Maestro area `notes`, with a scripted engine in the `fake` app.
- The user needs an account and a paid API key with the chosen provider. Developing an engine needs a key for it too.
