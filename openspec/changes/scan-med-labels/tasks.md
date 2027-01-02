# Tasks

## 1. The medicine register

- [ ] 1.1 Write `scripts/update-med-register.py`, which makes `med-register.tsv` from Fimea's XML, with a test on a small made-up XML. Run it, and check that the file has about 10,600 rows and its date.
- [ ] 1.2 Add `MedRegister`, which finds a pack by its number, with unit tests for a known, an unknown and a malformed number.
- [ ] 1.3 Add Fimea's attribution to `THIRD_PARTY_NOTICES.md`, and how to update the register to `docs/`; check by following it.

## 2. Reading a label

- [ ] 2.1 Add `LabelParser` with unit tests on made-up lines: several lines of instructions, sideways text, a tilted photo, small print, a name repeated in the text, no top line, a package with `Vnr`, and only a blurred part.
- [ ] 2.2 Check the name against the label's other text, with unit tests for a misread digit, accents, and an ingredient without the trade name.
- [ ] 2.3 Add ML Kit behind `TextRecognizer`, with its model in the app and only the needed kinds of processor; check that the release has only `arm64-v8a`, and how much larger it is.
- [ ] 2.4 Add `LabelReader` with the photo's file, and unit tests that the file is gone after reading, after a failure, after cancelling, and when the app starts.

## 3. The form

- [ ] 3.1 Extend the contract and `MedFormProcessor`, with processor tests that run without Android for every scenario of `label-scan` that concerns the form, including undo, a second scan, a request that was under way, and a restored state.
- [ ] 3.2 Add the button and the card to the form, with texts that screen readers read, and take the photo through a `FileProvider`. Cover scanning, undoing, cancelling and nothing found with screen tests.
- [ ] 3.3 Add previews with `@ScreenshotTest` for a scanned label, another name, and nothing found; look at the pictures in light and dark.

## 4. Settings

- [ ] 4.1 Add the section about scanning with the register's date, a processor test, and new pictures of the settings.

## 5. The whole

- [ ] 5.1 Add `ScriptedCamera` and its made-up labels to the `fake` flavor, and check that neither is in a production build.
- [ ] 5.2 Add the Maestro area `scan`: a new med from a sticker, a new sticker for an old med with undo, and nothing found. All pass on the emulator with the real ML Kit, without a connection.
- [ ] 5.3 Read real photos once on the emulator, outside the repository. No wrong name, and no personal data in a note. Only whether this passed is reported in public.
- [ ] 5.4 Update `docs/test-strategy.md`, `docs/pixel-checklist.md` (real stickers, also from another pharmacy; no copy of the photo in the gallery) and the README; check that the links in them work.
- [ ] 5.5 Run the unit tests, `codeQuality`, the debug build, and the Maestro areas `meds`, `notes` and `scan`. All pass.

## Workflow follow-up

- Archive the change as the last commit of the pull request.
