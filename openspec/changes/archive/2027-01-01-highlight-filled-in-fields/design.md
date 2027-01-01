# Design

## Context

See proposal.md for why. What is there now:

- `FillIn.Done(before, hadOwnTimes)` is in `MedFormState` until the next `Change` intent, which clears it. `changes` is worked out from it with `changesFrom`, and the card in `NoteSection` shows that list.
- A `DraftTime` keeps its ID when its clock time or amount changes, so a time can be followed through edits.
- The colors come from the user's wallpaper, so no fixed color can be relied on to differ from the rest. `isChosenByApp` is shown as text in `tertiary`.

## Goals / Non-Goals

**Goals:** which values are highlighted is decided in the state and tested without a screen.

**Non-Goals:**

- Showing how sure the model is. The models don't say it reliably, and a value without a highlight would look safe.
- Having the user confirm each value, or keeping them from saving before they do. Saving is the confirmation.
- Remembering after saving what came from a note.

## Decisions

### 1. The state keeps which values are highlighted

`MedFormState` gets `highlights: Highlights`, which is serializable so that it survives Android ending the process:

```kotlin
data class Highlights(val fields: Set<Field>, val clockTimes: Set<String>, val amounts: Set<String>)   // the sets of strings are IDs of times
enum class Field { NAME, DAYS, LAST_DAY, ALONE }
```

One pure function compares two drafts and returns the values that differ. Both steps use it:

- Filling in adds what differs between the draft before and after. For a new med, its default time doesn't count as a value the user had, as with `hadOwnTimes` now. A blank amount is never highlighted, as nothing was filled in, and neither is the amount that the user had entered at that default time.
- `Change` removes what differs between the draft before and after. Times that were removed go with it.

Days count as one value, with their kind, weekdays and numbers, and so does being taken alone with its wait. Undoing returns to the highlights from before, which `FillIn.Done` keeps next to the draft.

*Alternative:* working them out by comparing with the draft as it was filled in, without keeping anything. But then a highlight would come back when the user types the same value again, and filling in twice would lose the first ones.

### 2. Only what changed, not everything the note says

If the form already had the value, the user has chosen or checked it before. If everything that the note confirms were highlighted too, most of the form would be, and nothing would stand out. The cost is that a new med's "Every day" isn't highlighted when the note says it, because that is the form's default.

### 3. `tertiaryContainer` and an icon

Material 3 has the tertiary colors for accents that stand out from the primary ones, and `onTertiaryContainer` on `tertiaryContainer` is readable with every wallpaper, in light and dark. The other colors aren't: the container can be light in a dark theme. So everything inside a highlight uses only these two, by giving it a color scheme of its own. The error color keeps its meaning, and wins when a value has a problem.

| Value | How |
|---|---|
| Name, amount | The text field's container, with the icon at its end |
| Clock time | The container of its button, with the icon |
| Days | The container behind the chosen kind and its fields, with the icon |
| Last day | The container of its date button, with the icon |
| Taken on its own | The container behind the switch's row and the waits, with the icon |
| The card with the changes | The container of the card, with the icon |

The container can be close to the background in lightness, so the icon is needed for those who don't see the difference in color. `Highlight.kt` has all of it. Screen readers get it from the icon's description, which is read together with the value. Only a text field has it as its `stateDescription`, as descriptions inside a field aren't read. Elsewhere that would replace "on" or "selected".

The layout around a value is the same with and without its highlight. The highlight goes away at the first key press, and another layout would take the focus from the field.

*Alternative:* an animation or a flash when filled in. It is gone before the user has scrolled to the value.

### 4. The screen's contract

- **State:** `highlights` as above. Composables get whether their value is highlighted, and decide nothing.
- **Intents and side effects:** no new ones.
- **Repositories:** `MedFormProcessor` uses the same ones as now.

## Risks / Trade-offs

- [A value without a highlight may look as if it needed no checking, though the model may have missed something in the note] → the card still asks the user to check what was filled in, and the note is in the same form.
- [With a wallpaper of few colors, tertiary can be close to primary] → the icon is there too. Check it on the emulator with such a wallpaper, in light and dark.
- [A new med can have most of its fields highlighted] → that is right, as all of them came from the model.
