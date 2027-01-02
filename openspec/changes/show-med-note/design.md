# Design

## Context

See proposal.md for why. `Reminders` makes a `ReminderView` of the alarm's state and the names in `MedStore`, for the ringing screen, Today and the notification. `MedStore` has the note of each med. `RingingProcessor` keeps an answer given on a locked phone until the phone is unlocked.

## Goals / Non-Goals

**Goals:**
- The instructions are one tap away when the med is taken.
- No note is readable by somebody who can't unlock the phone.

**Non-Goals:**
- Keeping what the note was when an old dose was taken.

## Decisions

### 1. The note as it is now

`DueMed` gets `note`, empty if there is none. It is read from the med as it is saved now, and not kept with the dose like the name and the amount: instructions that the user has just corrected are the ones to follow. Nothing is added to `DoseDetails`, which is stored and shared between phones. A due dose whose med was deleted has no note.

Before the first unlock there are no meds to list, and so no notes.

### 2. Below the buttons

The top part of the card, with the name, amount and time, is one thing to tap, with an arrow at its end. The note opens below the med's buttons. So they don't move under a finger that is about to tap, and a long note on a med that is due alone doesn't push them out of view. The cards below it do move down.

*Alternative:* above the buttons, beside what it is about. It reads better, but moves the buttons.

*Alternative:* always show the first line. It takes room from every med, and a note copied from the pharmacy's sticker often begins with what the card already says.

### 3. State and intents

- `RingingState` and `TodayState` get `openNotes`, the doses whose notes are shown. A dose that is no longer due is dropped from it.
- `ToggleNote(dose)` on both screens.
- A note opens by itself when the due doses become a single one that wasn't due before, or when the screen opens with a single one. Not when the others were answered: the card would grow just as the user looks for its buttons.

What is opened by itself, and what is dropped, is the same on both screens, and is one plain function.

### 4. On a locked phone

`ToggleNote` on a locked phone keeps the dose as `pendingNote` and uses the same `AskToUnlock` as an answer. Once the phone is unlocked the note opens, and if unlocking is cancelled it is forgotten. An answer and a note can't wait at the same time: the later one counts.

The ringing screen stays open for an answer that waits, but not for a note. If the reminder goes quiet meanwhile, the note is on Today.

The screen can be left open and the phone locked, such as during a call. So when it comes to the front on a locked phone, `ScreenShown` closes all notes. The processor asks `PhoneLock` each time, as it does for answers, and the state never says that a note is open on a locked phone.

The notification is made from the same `ReminderView`, and doesn't use the note. A test checks that.

### 5. Screen readers and tests

The top part of a card with a note is announced as something that can be expanded or collapsed, with "Show note" and "Hide note" as what a tap does. A card without a note can't be tapped there.

The new things to tap get test tags as in #70: `due-med` for the card, and `due-med-note` for its top part.

Unit tests without Android cover the processors: each scenario, and the rule for opening by itself. Screen tests cover the tap, the line breaks, and a locked phone. Pictures: a ringing screen with one note open among three meds, and a med alone with a long note, light and dark. No new Maestro flow: unlocking is the same as for answers, which has one.

## Risks / Trade-offs

- [The arrow tells anyone that a med has a note] → Its name and amount are there already.
- [The reminder goes quiet while the user reads, and the screen closes] → As now for everything on it. The note is then on Today.
- [A tap meant for "Taken" opens the note] → Nothing is recorded, and the buttons stay where they are.
