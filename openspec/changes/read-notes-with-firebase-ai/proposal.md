# Proposal

## Why

Filling in from a note needs an account with a service of its own today, and a connection. With Firebase AI Logic, the Google sign-in that the app already has is enough, and on recent Pixels Gemini Nano can read a note without sending it anywhere.

## What Changes

- The settings offer a second service for reading notes, "Google Gemini", next to OpenRouter. The user chooses it, and it is never the default.
- It has two ways of reading, and the user chooses one:
  - **Automatic**: online when the user is signed in and there is a connection, and otherwise on the phone.
  - **Only on this phone**: never online, also when signed in.
- The settings say that reading on the phone makes more mistakes. After filling in, the form says whether the note was read online or on the phone.
- The phone's model is downloaded only when the user asks for it. On phones without Gemini Nano, only reading online is possible.
- Whoever has chosen OpenRouter keeps it as it was.
- Online requests are accepted only from the app itself and from signed-in users.

Not in this change: reading photos with Gemini instead of ML Kit's text recognition, other Gemini models, a chat, and a paid plan for the Firebase project.

## Capabilities

### New Capabilities

- `on-phone-reading`: reading notes with the phone's own model: when it is used, getting the model, and never sending the note.

### Modified Capabilities

- `engine-settings`: a service can be connected with the app's own Google sign-in, or need no connecting at all. An automatic way of reading is allowed when the user has chosen it. A new service doesn't change what was chosen.
- `note-fill-in`: what goes along with the note to a service that uses the sign-in, and saying where a note was read.

## Impact

- `noteparser`: engines that don't work over plain HTTP, and evals of answers collected on a phone.
- `androidApp`: the new engine, the settings, the models screen and the form. New dependencies: `firebase-ai`, `firebase-appcheck-playintegrity`, `firebase-appcheck-debug` (debug builds only) and ML Kit's `genai-prompt`. The app grows, which #34 makes up for.
- Firebase project `remind-med-e8889`: AI Logic with the Gemini Developer API on the free plan, App Check, and only signed-in users.
- Terms: the free tier is meant to be used by the app's developer. Google's terms demand a paid plan for apps offered to users in the EEA, so that has to change before anyone else uses this.
