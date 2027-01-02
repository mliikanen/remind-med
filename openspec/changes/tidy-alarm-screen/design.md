# Design

## Context

See proposal.md for why. `RingingScreen` has a scrolling column with the title, the status and `DueMeds`, which ends with "Take all". The snooze bar, the snooze buttons and the hint are below it on the same background. `DueMeds` and `SnoozeButtons` are shared with Today, which scrolls as one page.

## Goals / Non-Goals

**Goals:**
- Three meds fit on a Pixel without scrolling, and two with the snooze bar in view.
- The most likely answer is never cut or hidden.

**Non-Goals:**
- Smaller areas to touch. Somebody who has just woken up has to hit them.

## Decisions

### 1. A panel above the meds

The panel is a `Surface` in `surfaceContainer` with large rounded top corners, reaching the edges and the bottom of the screen. The meds scroll behind its corners. They have room at the end, so that the last one can be scrolled clear of the panel.

The cards have `surfaceContainerHighest`, so they stand out from both. The colours come from the wallpaper's palette as everywhere else, and the pictures show whether the difference is clear enough in light and dark.

*Alternative:* fade the meds out at the edge. It hides the line, but doesn't say what is above what.

### 2. "Take all" on the panel

It is the first button of the panel. With one med there is no "Take all", as now: the med has its own buttons. Before the first unlock the panel has "Take all" and "Skip all", as there are no cards.

So `DueMeds` is split into the cards and the answers for all of them. Today shows the two together as now.

*Alternative:* leave it at the end of the list. With many meds it would have to be looked for while the alarm rings.

### 3. The snooze bar comes on top

The bar is the first thing on the panel, which grows upwards. So nothing below it moves while the user presses a button.

### 4. What gets smaller

| | Now | After |
|---|---|---|
| Title | display, two lines | headline, one line |
| Med | name, amount and time on three lines | name, then amount and time on one |
| Space in and between cards | 16 and 12 dp | 12 and 8 dp |
| Snoozes | a row of three, and "Other" below | a row of four |
| Hint | always below the snoozes | after the meds |

The buttons of a med keep the 48 dp that Android recommends, and "Take all" and the snoozes their 64 dp. Long amounts and large text wrap to more lines, and the row of snoozes to two rows.

The hint is something to learn once, not to read at each alarm, so it can scroll away. During a call it is left out, as now.

### 5. State and intents

`RingingState`, its intents and its processor don't change, nor do those of Today. This is only about how the same state is shown.

### 6. Tests

Screen tests on a small screen check the three scenarios. New pictures: six meds, light and dark, also with the snooze bar, and six meds with large text. The present pictures of the ringing screen and Today change. No new Maestro flow: the texts of the buttons stay the same, so the present flows cover it.

## Risks / Trade-offs

- [On a small screen with large text and the snooze bar, little room is left for the meds] → They scroll, and the bar is there only while a snooze runs. A picture shows that case.
- ["Take all" is nearer the snoozes, and could be hit by mistake] → It is the only filled button, and has the "Snooze" heading between it and them. On a locked phone it also asks for unlocking.
- [A new user doesn't see the hint with many meds] → It shows with few meds, and the snooze buttons are always there.
