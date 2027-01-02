# Design

## Context

See proposal.md for why. Tried on the emulator (Android 17, with a PIN) on 2027-01-02, with full-screen alarms turned off:

| Situation | What happens |
|---|---|
| Locked, screen off | Sounds and vibrates. The screen stays dark |
| The user turns the screen on | The notification is on the lock screen, collapsed, with the names of the meds. Snooze shows once it is expanded, and works without unlocking |
| Tapping the notification there | The ringing screen opens over the lock screen, without unlocking |
| Volume or power before that | The volume changes, or the screen turns off. The alarm goes on |
| Another app in use | The notification stays on top, with the snooze button showing |
| The screen turns off while it rings | The alarm goes on. The service posts the notification again to open the ringing screen, which does nothing here |

So `RingingService` needs no changes. It goes on asking for the full screen, and Android decides. When Android refuses, it still keeps the notification on top for as long as it rings, which a notification that doesn't ask wouldn't get.

## Goals / Non-Goals

**Goals:** one way of ringing in the code, whatever the permission is.

**Non-Goals:**

- Catching the volume or power button without the ringing screen.
- Turning the screen on without the permission. Android keeps that behind another special permission, which the user would have to grant in the settings too. Who goes there can allow full-screen alarms instead.

## Decisions

### 1. The app doesn't check the permission when it rings

*Alternative:* leave out the full-screen intent when it isn't allowed. That takes a check that can be out of date, and the notification would no longer stay on top.

### 2. No "Take all" in the notification

On the lock screen it would be hidden until the notification is expanded, so it takes two taps. Tapping the notification and then "Take all" on the ringing screen takes two as well, and shows each med and its amount first. A wrong tap on the lock screen would record doses as taken that weren't, and there is no undo for that.

*Alternative:* the button, which saves one tap while the phone is in use.

### 3. The warning

> Full-screen alarms are not allowed. Reminders still ring, but the screen stays dark, and the volume and power buttons don't snooze until you tap the notification.

Each `Problem` says whether it can make the user miss a reminder. If so, its card is in the theme's error color, otherwise in the secondary one. "Fix" takes the color of the card's text, as the theme's button color can't be read on every card. The enum's order puts the serious ones first. The text says it too, as not everyone sees the difference in color.

Today's contract stays: its state has the same list of `Problem`, and there are no new intents, side effects or repositories.

*Alternatives:* the tertiary color, which the med form uses for what is worth a look. In the dark theme it is brighter than the error color, so the milder warning would stand out more. Or the error color only for notifications. But with the alarm volume at its lowest a reminder can go unheard, which is no better than unseen.

## Risks / Trade-offs

- [With the screen dark, a user may not find out how to make it stop] → it is the phone's own lock screen behavior, the notification is the first thing there, and the warning says so beforehand.
- [Pixels may show a notification differently from the emulator, such as on an always-on display] → a check in `docs/pixel-checklist.md`.
