# Proposal

## Why

An alarm that sounds in the middle of a call disturbs everyone in it, and the user can't react to it properly anyway (#35). After the phone was off, the app has the opposite fault: it rings only for the newest reminder and records the others as missed, even if one of them was due an hour ago and could still be taken.

## What Changes

**During a call**

- A reminder that comes due makes no sound and doesn't vibrate. It shows as a notification, which can be answered or snoozed. It rings a few seconds after the call ends.
- An alarm that is already sounding goes quiet when a call is answered, and rings again after it.
- This covers phone calls, and calls in apps that tell Android about them, as Google Meet, Teams, Slack and WhatsApp should. It needs no permission.
- A phone that is only ringing for an incoming call isn't in a call yet.
- After 2 hours the reminder rings even if the call goes on. Otherwise an app that never tells Android that its call ended could silence reminders for good.

**After the phone was off**

- The newest reminder always rings, however old it is, and everything else that came due within the last 12 hours rings with it. Each med is asked about once, for its latest dose.
- Anything older is recorded as missed, and the reminder says how many there were, as now.
- Each med in a reminder shows when it was due, so that the user can skip one that is too late to take.

## Capabilities

### New Capabilities

- `reminder-calls`: how reminders behave during a call and when it ends.

### Modified Capabilities

- `alarm-recovery`: which reminders ring after the app couldn't run, and which are missed.
- `reminder-alarm`: a call is an exception to ringing on time, and each med shows when it was due.

## Impact

- The rules, the alarm service and the ringing screen in `androidApp`, and one new column in the alarm database.
- No new permission or library. Nothing changes in the account's data: each phone looks at its own calls.
- Apps that don't tell Android about their calls aren't noticed. The ones above have to be tried on the Pixel.
