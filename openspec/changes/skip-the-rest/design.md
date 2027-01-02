# Design

## Context

See proposal.md for why. `AnswersForAll` shows "Take all" on the alarm screen and on Today when more than one med is due, and below it "Skip all" before the first unlock. Each card's buttons and "Take all" use the same intent, `AnswerDoses(doses, answer)`. `ReminderView.doses` has only what is unanswered.

## Goals / Non-Goals

**Goals:**
- Any mix of answers takes as few taps as it has exceptions, and one more.
- Nobody skips everything by mistake.

**Non-Goals:**
- A question before skipping all. It would be in the way each time, also of somebody who means it.

## Decisions

### 1. Side by side, and unequal

"Skip all" is outlined and has the width that its text needs, about a quarter. "Take all" is filled and gets the rest. "Skip all" is at the end of the row, like "Skip" on each card. Both are 64 dp high, so the panel doesn't grow.

They flow to two rows where the text doesn't fit, in the same way as the snoozes: the widths grow with the text. Before the first unlock it is the same row, so there is one layout instead of two.

*Alternative:* a button of its own below "Take all". It takes the room of half a med at every alarm.

### 2. State and intents

The intents don't change: "Skip all" is `AnswerDoses(reminder.doses, SKIPPED)`, which the screen before the first unlock sends already. On a locked phone it asks for unlocking like every other answer.

### 3. The time of the choice decides

`RingingState.pending` keeps when the user chose the answer, and that time goes with it through `Reminders.answer` to the rules. `Dose.answered` takes an answer if the dose has none, or an older one. That is the same rule as for answers that arrive from the account (`combinedWith`), so the order in which they arrive doesn't matter. Waits and everything else go on counting with the real current time.

The time is the phone's clock, as for every answer. If a clock is wrong, so is the order.

*Alternative:* record the answer at once and take it back if the phone isn't unlocked. Then somebody who can't unlock the phone could stop the alarm.

### 4. Tests

Unit tests without Android check that the answers for all leave earlier ones as they were, for both answers. With two phones and a made-up account they check that the later choice counts on both, for each order of choosing and of arriving. Screen tests check the mixes on both screens, and that both buttons are in view on a small phone with large text. The pictures of both screens with several meds change. No new Maestro flow: "Skip all" is in the one for restarts already.

## Risks / Trade-offs

- [Somebody skips everything by mistake] → The button is narrower, outlined and away from the middle, and a locked phone has to be unlocked first. Taking back an answer is #72.
- ["Take all" becomes narrower] → It is still the widest button on the screen.
