# Proposal

## Why

Values that were filled in from a note stay highlighted until the user changes them. A value that is right is never changed, so it stays highlighted also after the user has checked it, and the form doesn't show what is left to check.

## What Changes

- A value loses its highlight once the user turns to it: when it gets the focus, or when they tap it. They don't need to change it.
- Losing a highlight is shown with a short animation. Getting one stays immediate.
- The card that lists what was filled in gets a "Got it" button. It clears all highlights at once, with the same animation, and closes the card.
- Turning to a value leaves the card and its "Undo" as they are. As before, undo is there until the form is changed, and now also until "Got it".

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `note-fill-in`: when a highlight goes away and how, clearing all of them, and until when filling in can be undone.

## Impact

- The med form in `androidApp`: its state, processor and screen. Nothing changes in what is saved or sent.
- The unit and screen tests. The Maestro flows stay as they are.
- Builds on `highlight-filled-in-fields` (PR #8).
