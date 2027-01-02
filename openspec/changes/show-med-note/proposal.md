# Proposal

## Why

A med's note often has its instructions, such as "With food, not with milk". They matter when the med is taken, but the note can only be seen by opening the med for editing (#68).

## What Changes

- On the alarm screen and on Today, **a due med that has a note gets an arrow**. A tap on the top part of its card shows the note, and another hides it. Cards without a note look as before.
- **The note opens below "Taken" and "Skip"**, so the buttons of that med stay where they were.
- **A med that comes due alone has its note open** from the start, as there is room for it.
- **On a locked phone the note needs unlocking**, also when the med is alone, as it can be more private than the name. The alarm goes on ringing meanwhile.

Roughly:

```
   +--------------------------------+
   | Iron                         v |
   | 1 tablet · Due 8:00 PM         |
   | (  Taken  )      (   Skip   )  |
   +--------------------------------+
   +--------------------------------+
   | Magnesium                    ^ |
   | 1 tablet · Due 8:00 PM         |
   | (  Taken  )      (   Skip   )  |
   | With food, not with milk.      |
   +--------------------------------+
```

**Out of scope**

- The note in the notification, in the history, and for doses that aren't due.
- Choosing whether notes show on a locked phone.
- Changing the note from these screens.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `reminder-alarm`: the note of a due med can be read where the med is answered.

## Impact

- `androidApp`: the med cards that the alarm screen and Today share, the state and processor of both, and what `Reminders` tells of the due meds.
- No change to the databases, the account, the alarm itself or the dependencies. The note is already stored on the phone.
