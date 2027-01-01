# Proposal

## Why

After filling in the form from a note, a card under the note lists what changed and asks the user to check it. The fields themselves look the same as those the user entered, they are often further down than the card, and the card goes away at the first edit. A wrong dose that came from the language model is then easy to miss.

## What Changes

- Every value that was filled in from the note is highlighted where it is in the form: the name, each clock time, each amount, the days, the last day, and being taken on its own.
- Only what filling in changed is highlighted. What the form already had, or kept because the note doesn't say it, looks as before.
- A highlight goes away when the user changes that value, and the others stay. So they outlast the card with the list of changes.
- A small icon goes with the color, and screen readers say that the value was filled in, so that it doesn't depend on seeing colors.
- The card that lists the changes has the same color and icon, which shows what they mean.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `note-fill-in`: adds that filled-in values are highlighted, until when, and that color isn't the only sign.

## Impact

- The med form: its state, processor and screen in `androidApp`. Nothing is added to what is saved with a med, and `noteparser` isn't touched.
- The screen tests. The Maestro flows stay as they are.
- Builds on `add-note-fill-in` (PR #6).
