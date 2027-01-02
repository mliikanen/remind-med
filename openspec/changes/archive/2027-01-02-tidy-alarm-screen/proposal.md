# Proposal

## Why

With two meds or more, the alarm screen cuts a card or the "Take all" button in a straight line in the middle, for no visible reason (#57). "Take all" is what most alarms are answered with, and it is the first thing to be cut.

## What Changes

- **The ways to answer and snooze are on a panel** at the bottom, with a colour of its own and rounded top corners. The meds scroll under it, so that it is clear why one is cut.
- **"Take all" moves to the panel**, above the snoozes, and is always in view.
- **Each med takes less height**: the amount and the time it was due share a line. The buttons stay as easy to hit as now.
- **"Other" joins the row of snooze lengths**, instead of having a row of its own.
- **The "Snooze" heading** goes from the alarm screen, with more space above the lengths instead. The hint says what they are.
- **The hint about the volume and power buttons** moves to the end of the meds. It is in view when there are few of them, and scrolls away when there are many.

Roughly, with four meds:

```
   Time for your meds

   +--------------------------------+
   | Iron                           |
   | 1 tablet · Due 8:00 PM         |
   | (  Taken  )      (   Skip   )  |
   +--------------------------------+
   +--------------------------------+
   | Magnesium                      |
   | 1 tablet · Due 8:00 PM         |
   | (  Taken  )      (   Skip   )  |
   +--------------------------------+
   +--------------------------------+
   | Vitamin D                      |
  /----------------------------------\
  |  (           Take all           )  |
  |                                    |
  |  (10 min) (30 min) ( 1 h ) (Other) |
  +------------------------------------+
```

**On Today** the same cards and the same row of snoozes get smaller too. Everything there scrolls as one page, so it needs no panel, and "Take all" stays under the meds.

**Out of scope**

- Marking some meds taken and others skipped in one go (#58). It comes next, and its button goes where "Take all" is now.
- What the buttons do, the snooze bar, and the notification.
- A layout of its own for a phone on its side. It works as it does now, with a little more room for the meds.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `reminder-alarm`: the ways to answer and snooze stay in view on the ringing screen, however many meds there are.

## Impact

- `androidApp`: the ringing screen, and the med cards and snooze buttons that it shares with Today. The pictures of both change.
- No change to the state, the intents, the alarm, the stores or the dependencies.
