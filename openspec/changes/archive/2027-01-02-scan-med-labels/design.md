# Design

## Context

- The form already has a note, and fills itself in from it (`NoteReader`). This change only adds another way to get the note and the name.
- A small test with real labels showed what to expect. ML Kit read the instructions mostly right, but sometimes a digit wrong, also in a pack number. Some photos were too blurred to read.
- Finnish pharmacy stickers in that test shared this layout. Other pharmacies' may differ:

```
+---+------------------------------+---------+
| a | 12 34 56 SURNAME FIRST NAMES | price   |   <- pack number and the patient's name
| d | 2 tablettia aamulla          | pack,   |
| d | ja 1 tabletti illalla.       | name    |   <- instructions, in larger print
| r |                              | (side-  |
| . | ingredient    Käs:xx  Tark:  |  ways)  |   <- small print
|   | date  eRes:...  Ost:...      |         |
+---+------------------------------+---------+
```

- Photos of labels have personal health data and the repository is public. They, their text and what they say stay out of it, and all test data and examples are made up.

## Goals / Non-Goals

**Goals:**
- Anything uncertain ends in "not found", and never in a wrong name or in somebody's personal data in the note.
- Everything but the camera and the text recognition is plain Kotlin, tested without Android.

**Non-Goals:**
- Correcting misread text. The user compares the note with the label, as the form asks.
- Other countries' stickers.

## Decisions

### 1. The phone's camera app takes the photo

`ActivityResultContracts.TakePicture` gets a file in the app's private cache, shared with the camera app through a `FileProvider`. It needs no permission and no camera screen of our own.

- *A live camera in the app (CameraX)* could read until it finds something, which would help against blur. It needs the camera permission, another library and a screen of its own. It can replace this later without changes to the rest.
- *ML Kit's document scanner* is made for pages, has more steps than one sticker needs, and gets its parts through Play services.

### 2. ML Kit with its model in the app

`com.google.mlkit:text-recognition`, as decided earlier. The smaller variant gets its model through Play services, so the first scan could fail offline.

Its library comes for four kinds of processor, about 11 MB each, or 4.4 MB compressed. Android recommends not compressing it, as it would then be on the phone twice. ML Kit's code adds 5 MB more and its models 1 MB, so the release grows from 26 to 44 MB. The release gets only `arm64-v8a`, which all supported Pixels have. Debug builds also get `x86_64`, for the emulator.

ML Kit doesn't send the photo or its text, but [it sends Google statistics](https://developers.google.com/ml-kit/android-data-disclosure) such as device information and how long reading took, and its terms make the app responsible for telling so. The settings do.

### 3. Finding the instructions by the layout

`LabelParser` gets ML Kit's lines with their corners and turns them into `ScannedLabel(instructions, pack)`:

1. The top line starts with six digits, in pairs or not, and has capitalized words after them. The small print can start with six digits too, but not with such words.
2. Lines in the same direction (within 15°), below it and within its width, are candidates. This leaves out the sideways text.
3. They end at the small print: a line less than 70 % as high as those before it, or one with `eRes`, `Käs:`, `Tark:` or `Ost:`.
4. If something is missing, there are no instructions: when a line is further from the one before than the others are, or starts too far to the right.
5. Nor are there any if a word of the name on the top line is among them.

The limits come from the real labels. Without a top line there are no instructions: taking all the text instead would put names and addresses in the note, which can then go to a service.

Nothing but the result leaves the parser. No other text is in the form's state, which Kide's debug tools show, or in a log.

### 4. The name: number, register, and a second look

The pack number is the top line's, or on a package the six digits after `Vnr`. `MedRegister` finds its trade name, strength and ingredient.

One wrong digit gives another med's number in about 2 % of cases, computed from the register. Another strength of the same med is only 0.02 %. So the first word of the trade name or of the ingredient must also be somewhere in the photo's text, ignoring case and accents. A long word may have one or two misread letters, as that is common. And if another med whose number is one digit away fits the label too, neither is used: names can be alike, such as those of metoprolol and methotrexate. This leaves 1.5 % of the packs without a name. In all these cases the med is unknown.

### 5. The register is a file in the app

`scripts/update-med-register.py` downloads Fimea's register (200 MB of XML) and writes `med-register.tsv`: number, name, strength and ingredient, for human medicines on sale or withdrawn since 2022. That is 10,600 rows, 480 KB in the repository and 150 KB in the app. The first row has the register's date, which the settings show.

It is read from start to end when a label is scanned, so there is no database. Updating it is a pull request now and then: a med too new for it is unknown, and its name is typed.

*Downloading it on the phone* would always be up to date, but 200 MB is too much, and hosting a smaller one is another service to keep up.

### 6. The form

- `MedFormState` gets `scan: Scan?` (`Done` with the draft before it and what was found, or `NothingFound`), kept when Android ends the process, and `isScanning`, which isn't.
- Intents: `ScanLabel`, `Photographed(isTaken)`, `Scanned(label)`, `UndoScan` and `CloseScan`. Side effect: `TakePhoto(file)`.
- `MedFormProcessor` gets the repository `LabelReader` by its constructor. That has the photo's file, ML Kit behind the interface `TextRecognizer`, and `MedRegister`. The file always has the same name, so a photo taken while Android ended the process is still found. A photo that no form waits for is deleted when the user opens the app anew.
- A scan changes the draft like the user does. It ends a request for the earlier note and clears the result of an earlier filling in.
- "Scan label" is above the name, as it is the quickest way to start. Its result is shown in a card below it. The card says what was filled in, so the fields aren't highlighted: highlights stay for what the note filled in.

`SettingsState` gets the register's date, from the same repository.

### 7. Tests use a stand-in camera and the real reader

The `fake` flavor has a `ScriptedCamera` in place of the camera app, as it has a scripted engine and sign-in. It "takes" one of a few made-up labels, which a script draws and which are in that flavor only. In the Maestro flow the real ML Kit reads them on the emulator. Screen tests get a `TextRecognizer` that returns made-up lines.

Before merging, real photos are read once on the emulator, outside the repository. Nothing about what they say is written down here or in the pull request.

## Risks / Trade-offs

- [Other pharmacies' stickers may look different] → What doesn't fit the layout isn't filled in, and the form can still be typed. Trying stickers from several is on the Pixel checklist, and the rules are in one tested class.
- [A misread strength or amount in the note] → The card asks to check the note against the label. What the engine answers is checked against the note, which doesn't help if that is wrong.
- [The camera app might keep its own copy of the photo] → Checked on the Pixel: the gallery must not have it. If it does, a camera in the app replaces it (decision 1).
- [The last line of the instructions wasn't read, which leaves no gap] → The card asks to check the note against the label.
- [Blurred photos] → Advice and another try. If that happens often, the same.
- [A larger app] → 18 MB, more than the 5 MB first expected. Shrinking the release's code (R8) would probably make up for it, and is a change of its own.
