# label-scan Specification

## Purpose

Fills in a med's name and note from a photo of its pharmacy sticker or package, so that the user doesn't type them, while the photo and the personal data on the sticker stay on the phone and aren't kept.

## Requirements

### Requirement: A label can be scanned into the form
The system SHALL let the user take a photo of a pharmacy sticker or a package in the form of a new or an existing med, and fill in the med's name and note from it. It SHALL work without a connection.

#### Scenario: New med
- **WHEN** the user scans a sticker with the pack number of the made-up med "Testamed 20 mg" and the instructions "2 tablettia aamulla"
- **THEN** the form has the name "Testamed 20 mg" and the note "2 tablettia aamulla"

#### Scenario: Offline
- **WHEN** the phone has no connection and the user scans a sticker
- **THEN** the name and the note are filled in as with a connection

#### Scenario: No photo taken
- **WHEN** the user leaves the camera without taking a photo
- **THEN** the form is as it was

### Requirement: The note gets only the instructions
The system SHALL put the sticker's instructions in the note as they are printed, in place of the earlier note, and nothing else from the sticker.

#### Scenario: New instructions
- **WHEN** a med's note is "1 tabletti aamulla" and the user scans its new sticker, which says "2 tablettia aamulla"
- **THEN** the note is "2 tablettia aamulla"

#### Scenario: Instructions on several lines
- **WHEN** the sticker's instructions are printed on four lines
- **THEN** the note has all of them, in order, as one text

#### Scenario: Package without a sticker
- **WHEN** the med has a note, and the user scans a package that has a pack number but no sticker
- **THEN** the note stays as it is

### Requirement: The name comes from the pack number
The system SHALL fill in the name and strength of the med that the label's pack number has in the medicine register, if the form has no name. It SHALL NOT change a name that is there.

#### Scenario: Sticker first, then the package
- **WHEN** a sticker's pack number couldn't be read, and the user then scans the package, which has it printed
- **THEN** the name is filled in, and the note from the sticker stays

#### Scenario: Another name in the form
- **WHEN** the form has the name "Morning pill" and the label's pack number is that of "Testamed 20 mg"
- **THEN** the name stays, and the system tells that the label is for Testamed 20 mg

#### Scenario: Unknown pack
- **WHEN** the pack number isn't in the register
- **THEN** the name stays empty, the instructions are filled in, and the system says that it doesn't know the med's name

### Requirement: A misread pack number doesn't name another med
The system SHALL use the name for a pack number only if the trade name or the active ingredient is also on the label, and no other med with a number one digit away fits the label too. Otherwise it SHALL act as if it didn't know the med's name.

#### Scenario: One digit misread
- **WHEN** a digit is misread, so that the number is another med's, and the label has neither that med's name nor its ingredient
- **THEN** that med isn't named anywhere, and the system says that it doesn't know the med's name

#### Scenario: Meds with similar names
- **WHEN** the label fits two meds whose numbers differ by one digit
- **THEN** neither is named, and the system says that it doesn't know the med's name

### Requirement: Personal data on the label is left out
The system SHALL NOT show, save, log or send the names, the address, the prescriber or any other text of a label besides the instructions, the pack's name and its strength.

#### Scenario: Sticker with the patient's name
- **WHEN** the user scans a sticker with a name on the line above the instructions, and an address beside them
- **THEN** neither is in the note or anywhere else in the app

#### Scenario: A line of the instructions wasn't read
- **WHEN** there is a gap between the lines that could be read
- **THEN** none of them is filled in, and the system says that it found no instructions

#### Scenario: Instructions can't be told apart
- **WHEN** the sticker's text is readable, but the system can't tell where the instructions begin
- **THEN** none of the text is filled in, and the system says that it found no instructions

### Requirement: The photo isn't kept
The system SHALL read the photo on the phone, SHALL NOT send it or its text anywhere, and SHALL delete it once it is read.

#### Scenario: After reading
- **WHEN** a photo was read, whether or not anything was found
- **THEN** the app has no copy of it

#### Scenario: Closed while the camera was open
- **WHEN** Android ends the app while the user takes the photo, and the user doesn't come back to the form
- **THEN** the photo is deleted when the user opens the app the next time

### Requirement: Scanning doesn't send the note
The system SHALL NOT fill in the rest of the form from a scanned note until the user asks for it.

#### Scenario: Instructions that name an illness
- **WHEN** the scanned instructions end with what the med is for
- **THEN** nothing is sent, and the user can remove it from the note before filling in from it

### Requirement: What was read is shown and can be undone
After scanning, the system SHALL show what it filled in and ask the user to check it against the label. It SHALL let the user undo the scan in one step until they change the form, fill in from the note, or say that they have seen it. It SHALL NOT save anything by itself.

#### Scenario: Undo
- **WHEN** a scan replaced the note of a med, and the user undoes it
- **THEN** the form is as it was before the scan, with its earlier note

#### Scenario: App closed in the background
- **WHEN** a label was scanned, and the user comes back to the form after Android closed the app in the background
- **THEN** the scan's result is still shown and can be undone

### Requirement: A label that can't be read changes nothing
When the system finds neither instructions nor a med's name on the photo, it SHALL leave the form as it was, say so, and offer to scan again.

#### Scenario: Blurred photo
- **WHEN** the photo is too blurred to read
- **THEN** the form is as it was, and the system advises to hold the phone still, with the whole sticker in the picture, and offers to scan again

### Requirement: Settings tell what scanning uses
The settings SHALL tell that labels are read on the phone, that the reader sends its maker statistics about its use but not the photo or its text, and where the meds' names come from and as of what date.

#### Scenario: Looked up
- **WHEN** the user opens the settings
- **THEN** they see this, whether or not a service for reading notes is connected
