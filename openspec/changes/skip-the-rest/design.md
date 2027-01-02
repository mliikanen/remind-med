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

"Take all" has two thirds of the width and is filled. "Skip all" has one third and is outlined, and is at the end of the row, like "Skip" on each card. Both are 64 dp high, so the panel doesn't grow.

They flow to two rows where the text doesn't fit, in the same way as the snoozes: the least width of each grows with its text. Before the first unlock it is the same row, so there is one layout instead of two.

*Alternative:* a button of its own below "Take all". It takes the room of half a med at every alarm.

### 2. State and intents

`RingingState`, `TodayState` and their intents don't change: "Skip all" is `AnswerDoses(reminder.doses, SKIPPED)`, which the screen before the first unlock sends already. On a locked phone it asks for unlocking like every other answer.

### 3. Tests

Unit tests without Android check that the answers for all leave earlier ones as they were, for both answers, and also if a med was answered on another phone while the answer waits for the PIN. Screen tests check the mixes on both screens, and that both buttons are in view on a small phone with large text. The pictures of both screens with several meds change. No new Maestro flow: "Skip all" is in the one for restarts already.

## Risks / Trade-offs

- [Somebody skips everything by mistake] → The button is narrower, outlined and away from the middle, and a locked phone has to be unlocked first. Taking back an answer is #72.
- ["Take all" becomes narrower] → It is still the widest button on the screen.
