# Proposal

## Why

One wrong tap on "Take all" or "Skip all" answers every med that is due and ends the alarm, and it can't be taken back there (#74). Both are big buttons at the bottom of a screen that people use half asleep.

## What Changes

- **"Take all" and "Skip all" have to be held** for 0.6 seconds, on the alarm screen and on Today. While held, the button fills up from the left, like the bar that shows a snooze. When it is full, the meds are answered, and the phone confirms it with a short vibration.
- **Letting go early answers nothing.** The button empties at half the speed, and holding it again goes on from where it is. There is no other hint: a short tap shows the fill begin and go back.
- **Screen readers, switches, voice control and keyboards need no holding.** They press the buttons as before.

**What stays a tap**

- "Taken" and "Skip" of each med. They are used the most, and a slip concerns one med.
- The snoozes. A wrong one does little harm, and quieting the alarm has to be quick.

**Out of scope**

- Taking back an answer (#72). Holding makes wrong answers for all meds unlikely, but not those for a single med.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `reminder-alarm`: the answers for all meds have to be held.

## Impact

- `androidApp`: the two buttons, which the alarm screen and Today share, and the fill of the snooze bar, which they reuse.
- The screen tests and the Maestro flows that tap "Take all".
- No change to the state, the intents, the rules, the stores, the account or the dependencies.
