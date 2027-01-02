# Design

## Context

See proposal.md for why. `AnswersForAll` in `ui/ReminderContent.kt` has both buttons, for the alarm screen and Today. `SnoozeBar` draws its text twice, in two colours, and shows the second copy only as far as it is filled, so that the text stays readable at the edge.

## Goals / Non-Goals

**Goals:**
- A tap by mistake answers nothing, and the user sees why.
- Nobody who can't hold a button loses the use of it.

**Non-Goals:**
- A setting for it, or for how long to hold.

## Decisions

### 1. 600 ms

Android's own long press is 400 to 500 ms, which a hand resting on the screen can reach. 600 ms is a little longer, and the fill shows what is happening. It is one constant, to be tried on the phone.

*Alternatives:* a question after the tap takes a second aim at another spot, at every alarm. Undo is #72, and needs more.

Let go, the button empties in 1.2 s, and holding it again goes on from there. So a finger that slips needn't start from nothing. Once it has acted, it stays full until the finger is lifted, and is then empty at once, so that a tap right after can't fill it again.

### 2. One fill for both

The two layers of `SnoozeBar` move to a composable of their own, `Filling(part, shape, empty, full)`, which the bar and a new, reusable `HoldToActivateButton` use. The bar looks as before, which its pictures verify. The button looks like today's until it is held. The fill takes the place of the ripple.

### 3. The time isn't measured by an animation

With animations turned off in the phone's settings, Compose ends them at once. The button would then answer at the first touch. So a small class, `Hold`, adds up the time between frames, in both directions.

### 4. The gesture

The finger has to stay on the button, and scrolling Today ends the hold as it ends a tap. When `reminder.doses` changes, the button is empty, and the finger has to be lifted first. So the user never answers a med that appeared under their finger. The answer is given when the button is full, not when the finger is lifted, and that is the time that counts between phones.

### 5. Without touch

The button's default accessibility action (`onClick` in its semantics) gives the full answer at once. TalkBack runs it on a double tap, Switch Access on a selection, and Voice Access on "tap take all". Enter on a keyboard does the same.

- It has a label that says what it does, so TalkBack reads "Take all, button, double-tap to mark 3 meds as taken".
- It has no long-press action. TalkBack would offer that as well, and the user would have to work out the difference.
- The fill is for touch only, and is never read out.

### 6. State, intents and side effects

None change, on either screen: a full hold sends the same `AnswerDoses` as the tap does now, and the processors go on using `Reminders`. How far a hold is belongs to the gesture, like a pressed button, and is kept in the composable.

### 7. Tests

- Screen tests hold, tap, press without touch and have animations turned off. Tests of the button alone let go, hold again, slide off and change the subject during a hold, with the time of the test clock.
- A picture of both buttons half full, in the light and dark theme.
- The Maestro flows that tap "Take all" hold it instead. No new flow.

## Risks / Trade-offs

- [Somebody doesn't find out that it has to be held, while the alarm rings] → The button visibly begins to fill at the first tap, and each med still has its own answers and the snoozes.
- [Before the first unlock after a restart, these two are the only answers] → They work the same there.
- [Shaky hands slide off] → The whole button counts, which is 64 dp high, and each med can be answered with taps.
