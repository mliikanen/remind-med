# Proposal

## Why

When several meds are due, "all but one taken" is two taps: "Skip" on the one, and "Take all" for the rest. The opposite takes a tap on every med, as there is no "Skip all" (#58).

## What Changes

- **"Skip all" beside "Take all"**, on the alarm screen and on Today, when more than one med is left.
- **It is narrower and only outlined**, so that it isn't hit by mistake half asleep. "Take all" stays the wide, filled button.
- Both answer **only the meds that are still listed**. A med that was answered on its own has disappeared from the list, and its answer stays as it was. This is how "Take all" works already, and is now written down and tested.
- **Between phones, the answer that was chosen last counts**, also when a phone had to be unlocked first. Until now such an answer got the time of the unlocking, and was dropped if an answer from another phone had arrived by then, even an older one.
- Before the phone is first unlocked after a restart, "Take all" and "Skip all" are side by side too, instead of one above the other.

```
  /----------------------------------\
  |  (     Take all     ) ( Skip all ) |
  |                                    |
  |  (10 min) (30 min) ( 1 h ) (Other) |
  +------------------------------------+
```

**Out of scope**

- Taking back a wrong answer (#72).
- Choosing an answer for each med first, and recording them together. Answering the exceptions first gives the same with as few taps.
- Answering from the notification.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `reminder-alarm`: one action also skips all the meds that are left, and both answer only the meds that are still listed.
- `sync`: what the time of an answer is when the phone has to be unlocked first.

## Impact

- `androidApp`: the answers for all meds, which the alarm screen and Today share, and their pictures.
- The state of the alarm screen and the rules for answers: an answer that waits for unlocking keeps the time at which it was chosen.
- No change to the intents, the stores, what is sent to the account, or the dependencies.
