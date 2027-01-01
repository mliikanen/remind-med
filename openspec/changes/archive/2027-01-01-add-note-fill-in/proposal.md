# Proposal

## Why

Setting up a med means turning the pharmacy's instructions into times, days and amounts by hand, and the instructions themselves are kept nowhere. The user wants to keep them with the med, and to have the form filled in from them.

## What Changes

- Each med can have a **note**, kept exactly as written. It is for the pharmacy's instructions, or anything the user types.
- A **Fill in from note** button in the med form sends the note to a language model and fills in the form with what the note says. It works for a new med and for an existing one.
- The user sees what was filled in, can undo it in one step, and saves as before. Nothing is saved on its own.
- Anything the note doesn't say stays as it was or is marked for the user to check. The app says so when it can't set up what the note describes, such as a med taken only when needed.
- The first time, that button asks the user to **connect OpenRouter**: they sign in and approve in the browser, come back and choose a model, and the form is filled in. There is no key to copy, and with a free model nothing to pay.
- **No model is chosen until the user chooses one**, as it decides what they pay. The list starts with the models that passed our evals. The service's other models can be chosen too, grouped by how suitable they seem. Each shows what it costs now. New **settings** screen: changing the model, and disconnecting. The app never changes the model by itself. If the model can't be used, it says why and guides the user to choose another or to add credit.
- The app gets network access, used only for this. **Reminders and everything else keep working offline.**
- For developers: adding a provider takes one new file and one line, and the settings then show it without changes to them. A command measures how well a model reads instructions before the app recommends it.

**Out of scope, each a later change:**
- Scanning the sticker and the packaging with the camera. It will put text in the same note and use the same button.
- Offering more providers than OpenRouter, self-hosted engines, and a chat for describing meds.
- Adding over-the-counter meds by the barcode on the pack.
- Reminders or logging for meds taken when needed, and amounts that change over time.
- Evaluating the free GLM-5.3, and how often it answers.
- On-device models. Gemini Nano was tried on a Pixel 11 Pro and misread most instructions.

### Assumptions to confirm

| Assumption | Value |
|---|---|
| Times for words | Morning 08:00, noon 12:00, afternoon 16:00, evening 20:00, bedtime 22:00 |
| Only a number of times a day | 1: 08:00. 2: 08:00, 20:00. 3: 08:00, 14:00, 20:00. 4: 08:00, 12:00, 16:00, 20:00. More: spread evenly from 08:00 to 22:00 |
| Existing med, same number of times | Its times are kept unless the note names others, and only the amounts change |
| Name | Filled in only if the note has it and the name is empty |
| "For 10 days" | Sets the end date, counted from the start date, or from today if the med started earlier |
| "Before other medicines", or apart from them | Sets "Take on its own", with the wait the note gives, or 30 minutes. Not for food or an empty stomach, nor for named medicines only |
| Where the note shows | In the med form only, not in reminders |
| A model is listed as tested when | It makes no dangerous mistake in the evals, and reads at least 80 % of the instructions fully right. Decided again after the first runs |
| Default model | None, always. The free GLM-5.3 can be chosen, but is listed as untested, as it was too busy to evaluate |
| Spending limit suggested for the app's key | $5, which the user can change when approving |

## Capabilities

### New Capabilities

- `note-fill-in`: filling in the med form from its note, what the user sees of it, and what happens when it can't be done.
- `engine-settings`: connecting to the service that reads notes, choosing its model, and protecting the key.

### Modified Capabilities

- `med-schedules`: a med can have a note.

## Impact

- New Gradle module `noteparser` without Android: the engines, the shared instructions to them, the checks on their answers, and the evals.
- `med.db` gets a migration, since testers have the previous version.
- The release gets the `INTERNET` permission. The build check that refused it keeps refusing Kide's debug tools.
- CI and `codeQuality` cover the new module. New Maestro area `notes`, with a scripted engine in the `fake` app.
- The user needs an OpenRouter account, which is free. Paid models need credit there. Developing an engine needs a key for it too.
- A small public page on the project's Firebase Hosting, through which the browser returns to the app (design decision 6).
