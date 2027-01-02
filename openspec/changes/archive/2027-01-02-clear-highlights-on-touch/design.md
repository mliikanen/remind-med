# Design

## Context

See proposal.md for why. What is there now:

- `Highlights` in `MedFormState` has the highlighted fields, and the IDs of the times whose clock time or amount is. `Change` removes what differs between two drafts, and clears `fillIn`, which the card shows.
- `Highlight.kt` has all the looks: `Highlight` around a part of the form, `ValueButton`, `ValueChip`, and the colors, icon and screen reader state of text fields. Each gets a Boolean and switches at once.
- The structure of the layout is the same with and without a highlight, so that a field keeps the focus. `NotesScreensTest` checks that.

## Goals / Non-Goals

**Goals:** the state still decides what is highlighted, and the animation is only in how it is drawn.

**Non-Goals:**

- Keeping track of what the user has checked, or keeping them from saving before they have.
- Clearing highlights by scrolling. What is on the screen hasn't necessarily been looked at.

## Decisions

### 1. Focus and taps are one signal from each element

Every highlighted element has a Compose interaction source, which tells both when it gets the focus and when it is pressed. One helper in `Highlight.kt` listens to it, and calls `onTurnedTo` at the first focus, or at the end of a press. A press that becomes a scroll is cancelled, so scrolling past doesn't count. A screen reader's own focus isn't the input focus, so reading doesn't count either. Its double tap does, but it calls the click without a press, so whatever has a click also tells it from there.

*Alternative:* `onFocusChanged` and the click handlers. Buttons, chips and switches don't get the focus from a tap, and a field that has it already doesn't get it again, so each kind of element would need its own code.

Tapping the choice that is chosen already sends a `Change` with the same draft. The processor ignores that, or it would end undo.

The form scrolls below the top bar and no longer behind it. What gets the focus is scrolled to the edge, and would be hidden there just when its highlight fades.

Anything in a part with several elements stands for the whole part: the days with their numbers, and being taken on its own with its wait.

### 2. The screen's contract

- **State:** as now.
- **Intents:** two new ones.
  - `TurnTo(values: Highlights)` removes these values from `highlights`. The draft, `fillIn` and a request that is going on stay as they are.
  - `GotIt` empties `highlights` and clears `fillIn`.
- **Side effects:** no new ones.
- **Repositories:** `MedFormProcessor` uses the same ones as now.

`TurnTo` has the same type as the state, so it needs nothing new to say "this amount" or "the days", and the removal is the one that `Change` uses already.

### 3. "Got it" closes the card

The card asks the user to check what was filled in, and "Got it" answers that. An open card without highlights in the form would still ask. The cost is that undo goes with it, as it does at the first change. "Undo" and "Got it" are beside each other, "Got it" last, as the one that most users want. The card that says that nothing changed has "Got it" too, as there can be highlights from an earlier filling.

*Alternative:* keep the card in a plain color with only "Undo". It takes space above the times, and there is no good moment for it to go.

### 4. One number drives the animation

Each element animates one number from 1 to 0 over 300 ms, and sets it to 1 without an animation. The container's color, the content's colors, the padding and the icon's opacity all follow it, so they can't come apart. The icon shrinks along with it, so that what is beside it moves without a jump. In a text field it is a suffix, as a trailing icon has a minimum width.

An option or chip keeps its own highlight when another one is chosen, so that it fades there too. The card fades and shrinks in the same time.

Material's text fields animate to a new color by themselves, which would make them later than the rest, both when a highlight comes and when it goes. While there is a highlight, they get a motion scheme that changes colors at once, so that they follow the number too.

What screen readers say follows the state at once, not the animation. Compose shortens animations to nothing when the phone is set to remove them.

*Alternative:* `animateColorAsState` for every color. There are about ten in the color scheme of a highlight, each with an animation of its own.

## Risks / Trade-offs

- [When the screen is built again, as when the phone is turned, a field can get its focus back, which would clear a highlight that the user hasn't turned to] → the highlights are in the saved state. A screen test builds the screen again with a highlighted field that has the focus. Nothing is animated then either.
- [The keyboard's "Next" goes to the next amount and clears its highlight, though the user may not look at it] → that is what was asked for, and the field is then on the screen with the cursor in it.
- [Halfway through, the text and its background pass through the same color, in the grey theme exactly] → the text's color changes in the middle fifth of the way, so that it can't be read only for a moment.
- [A user taps "Got it" without checking anything] → it is their choice, as saving is. Until now they could save just as well.
- [The tap that clears the highlight also moves the layout, as the padding goes] → the element itself keeps its structure and focus. A screen test taps and types at once.
