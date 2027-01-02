# Design

## Context

See proposal.md for why. `RingingActivity` shows over the lock screen, and sends each answer to `RingingProcessor`, which records it with `Reminders.answer`. Nothing looks at whether the phone is locked. It is the only way to answer on a locked phone: the notification has only snooze, and the home screen needs unlocking.

Tried with a prototype on the emulator (Android 17, with a PIN) on 2027-01-02, which asked Android to unlock with `requestDismissKeyguard`:

| Situation | What happens |
|---|---|
| The phone asks for the PIN | The alarm goes on, and the ringing screen stays open behind it |
| PIN entered | Android tells the app that it succeeded, and the ringing screen is in front, on an unlocked phone |
| Back | Android tells the app that it was cancelled, and the ringing screen is in front again |
| Power button | Cancelled, and the reminder is snoozed as now |
| Volume button | No snooze, as the keys don't reach the app there |
| After a restart, before the first unlock | The same. The answer is recorded |
| The phone isn't locked | Android reports an error, so the app must look first |

## Goals / Non-Goals

**Goals:** the processor decides whether an answer is recorded, so that no screen can go around it, and it can be tested without Android.

**Non-Goals:**

- Hiding the meds' names on the lock screen. They show as now.
- Asking for the fingerprint again on a phone that is unlocked already.
- Catching the volume buttons while Android asks to unlock. The screen for it is Android's own.

## Decisions

### 1. The ringing screen's contract

- **State:** new `pending`, the answer that waits for unlocking: its doses, and taken or skipped. Otherwise null.
- **Intents:** `AnswerDoses` as now. New are `Unlocked` and `UnlockCancelled`, which the activity sends with what Android told it.
- **Side effects:** the first one, `AskToUnlock`. The activity calls `requestDismissKeyguard`.
- **Repositories:** `Reminders`, as now. New beside it is `PhoneLock`, an interface with `isLocked`. Android's own is `KeyguardManager.isDeviceLocked`, and tests give their own.

`AnswerDoses` on an unlocked phone is recorded at once. On a locked one it becomes `pending`, with `AskToUnlock`. `Unlocked` looks at the lock again, records the pending answer only if the phone isn't locked, and clears it. `UnlockCancelled` clears it. An error from Android counts as `Unlocked`: it comes when there is nothing to unlock, and the processor looks for itself anyway.

`isDeviceLocked` is true only if the phone needs a PIN, fingerprint or the like. A phone that only needs a swipe isn't locked by it, which is as the proposal wants it.

*Alternative:* ask in the activity and send the intent afterwards. That is shorter, but leaves the rule in the one place that can't be tested without Android.

### 2. Answer first, then unlock

The buttons look the same on a locked phone. The tap says what the user wants, and unlocking confirms it. With a fingerprint that is hardly slower than now.

*Alternatives:* hide the answers on a locked phone behind an "Unlock to answer" button. It explains itself, but takes another tap every time. Before the first unlock it would have the advantage that the names show before answering. But "Take all" for "2 meds due" is accepted there today, and the user has just heard the alarm for them.

### 3. The screen stays while an answer is pending

A reminder rings for 5 minutes and then pauses, and the ringing screen closes with it. If that happens while the user enters their PIN, the answer would be lost without a word. So the activity doesn't close while there is a pending answer, and closes once it is recorded or cancelled. The answer is valid in a pause too, as it is on the home screen.

The same goes for an activity that is built again meanwhile. Switching to the dark theme does that, and so does turning the phone, which can take effect just as the phone is unlocked, as the PIN screen is upright. So the processor is kept across it, in a `ViewModel`. Android tells only the activity that asked about the unlocking, so the new one asks again if there is a pending answer.

The pending answer isn't saved for when the process dies. The reminder rings again then, and the user answers again.

### 4. The `reboot` helper waits for the new start

`reboot` in `maestro/device.sh` can find the old session still running and go on too early. In one of four tries with the prototype the ringing screen wasn't found after a restart, and this is the likely reason, though it wasn't proven. The helper compares Android's boot ID before and after.

## Risks / Trade-offs

- [Someone who helps with the meds but can't unlock the phone can no longer answer] → that is the purpose. They can snooze.
- [With wet or gloved hands the fingerprint fails, and the PIN takes time while it rings] → the snooze button and the volume and power buttons work without it. Cancelling takes one tap.
- [The volume buttons change the volume while Android asks for the PIN] → back or the power button ends it, and the power button snoozes.
- [A Pixel may unlock by face before the tap] → then the phone isn't locked, and the answer is recorded at once. A check goes in `docs/pixel-checklist.md`, with one for the fingerprint.
