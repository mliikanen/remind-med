# Proposal

## Why

The instructions for a med are already printed on the pharmacy's sticker, and typing them on the phone is slow and goes wrong easily. A photo of the sticker can fill in the med's name and note, and the rest of the form is filled in from the note as now.

## What Changes

- The med form gets a "Scan label" button, for a new med and for one that is there already. It opens the phone's camera, and the photo is read on the phone.
- The instructions on the sticker become the med's note. Everything else on it, such as the patient's name and address, the prescriber and the price, is left out at once.
- The med's name and strength come from the six-digit pack number (VNR), which the sticker and many packages have. The app brings the names from Fimea's register with it, so this works offline. A name that the user has entered stays.
- Since a number can be misread, the name is used only if the label's other text agrees with it.
- The form shows what was read, and it can be undone in one step. Nothing is saved before the user saves the form.
- Scanning never sends the note anywhere. The user checks it, and taps "Fill in from note" as now. Instructions can name an illness, which the user can remove first.
- Photos are deleted as soon as they are read.
- Settings tell what scanning uses: Google's ML Kit, which reads the photo on the phone but sends Google statistics about its use, and Fimea's register.

Not in this change: barcodes (#14), choosing an existing picture, and reading the name from a package's artwork.

## Capabilities

### New Capabilities

- `label-scan`: filling in a med's name and note from a photo of its pharmacy sticker or package, and what happens to the photo and the personal data on it.

### Modified Capabilities

None. `note-fill-in` stays as it is: only the note is sent, and only when the user asks.

## Impact

- The med form in `androidApp` (contract, processor, screen), a section in the settings, and new code that reads a label. What is saved stays the same.
- New dependency: ML Kit text recognition, with its model in the app. It makes the release 18 MB larger (44 MB, from 26), with only the code for the Pixels' kind of processor.
- New data: 10,600 packs from Fimea's open register (CC BY 4.0), 150 KB in the app, and a script that updates it.
- No camera permission: the phone's own camera app takes the photo. ML Kit adds the permission to see whether the phone is online (`ACCESS_NETWORK_STATE`), which Android grants without asking.
