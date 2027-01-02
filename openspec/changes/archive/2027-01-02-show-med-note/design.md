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

`DueMed` gets `note`, empty if there is none or it is only whitespace. It is read from the med as it is saved now, and not kept with the dose like the name and the amount: instructions that the user has just corrected are the ones to follow. Nothing is added to `DoseDetails`, which is stored and shared between phones. A due dose whose med was deleted has no note.

Before the first unlock there are no meds to list, and so no notes.

### 2. Between the med and its buttons

The whole card is one thing to tap, apart from its two buttons, with the standard ripple. The note opens below the name, amount and time, which have an arrow at their end, and the buttons come after the note: it is read before the med is answered. The buttons move only because the user just tapped the card.

The card changes its size in 200 ms. Only the size is animated: the text of a note that closes is gone at once, so that it can't linger on a phone that is being locked.

No note opens by itself, not even for a med that is due alone. A long one would push that med's buttons out of view, and on a locked phone, where most alarms ring, it couldn't open anyway.

*Alternative:* always show the first line. It takes room from every med, and a note copied from the pharmacy's sticker often begins with what the card already says.

### 3. State and intents

- `RingingState` and `TodayState` get `openNotes`, the doses whose notes are shown. A dose that is no longer due is dropped from it.
- `ToggleNote(dose)` on both screens.

### 4. On a locked phone

`ToggleNote` on a locked phone keeps the dose as `pendingNote` and uses the same `AskToUnlock` as an answer. Once the phone is unlocked the note opens, and if unlocking is cancelled it is forgotten. An answer that waits is recorded also if a note is asked for after it.

The ringing screen stays open for an answer that waits, but not for a note. If the reminder goes quiet meanwhile, the note is on Today.

The phone can be locked while the screen is open, such as during a call. So `ScreenLeft` closes all notes whenever the screen goes out of view, except when the phone is only turned. Asking `PhoneLock` when it comes back would be too late, as the note could show for a moment.

The notification is made from the same `ReminderView`, and doesn't use the note. A test checks that.

### 5. Screen readers and tests

A card with a note is announced as something that can be expanded or collapsed, with "Show note" and "Hide note" as what a tap does. A card without a note can't be tapped.

The card gets the test tag `due-med`, as in #70.

Unit tests without Android cover the processors: each scenario. Screen tests cover the tap, the line breaks, and a locked phone. Pictures: a ringing screen with one note open among three meds, light and dark. No new Maestro flow: unlocking is the same as for answers, which has one.

## Risks / Trade-offs

- [The arrow tells anyone that a med has a note] → Its name and amount are there already.
- [The reminder goes quiet while the user reads, and the screen closes] → As now for everything on it. The note is then on Today.
- [A tap that misses "Taken" opens the note] → Nothing is recorded, and another tap hides it.
- [A long note pushes the buttons of its med out of view] → They scroll into view, and "Take all" and the snoozes stay.
