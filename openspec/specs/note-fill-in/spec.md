# note-fill-in Specification

## Purpose

Fills in the med form from the instructions in the med's note, so that the user checks a schedule instead of entering it, without anything being saved or guessed behind their back.

## Requirements

### Requirement: The form can be filled in from the note
The system SHALL let the user fill in the form of a new or an existing med from its note. It SHALL start only when the user asks for it.

#### Scenario: New med
- **WHEN** the note says "1 tabletti aamulla ja 2 tablettia illalla 10 päivän ajan" and the user fills in the form from it
- **THEN** the form has 1 tablet in the morning, 2 tablets in the evening, every day, and an end date 10 days into the course

#### Scenario: Typing alone
- **WHEN** the user types or changes a note without asking to fill in the form
- **THEN** nothing is sent anywhere and the rest of the form stays as it is

#### Scenario: Empty note
- **WHEN** the note is empty
- **THEN** the form can't be filled in from it

### Requirement: Finnish and English notes
The system SHALL fill in the form from notes in Finnish and in English.

#### Scenario: English
- **WHEN** the note says "Take 1 tablet twice daily with food for 5 days"
- **THEN** the form has two times a day with 1 tablet each, and an end date 5 days into the course

### Requirement: Nothing is saved without the user
The system SHALL NOT save what was filled in until the user saves the form.

#### Scenario: Left without saving
- **WHEN** the form was filled in from the note and the user leaves and discards the edits
- **THEN** the med is as it was before

### Requirement: What was filled in is shown
After filling in the form, the system SHALL show what changed, with the earlier value of each, and ask the user to check it.

#### Scenario: Dose changed by a new label
- **WHEN** a med has 1 tablet at 08:00 and its new note says 2 tablets in the morning
- **THEN** the system shows that the amount changed from 1 tablet to 2 tablets

#### Scenario: Nothing to change
- **WHEN** the form already has everything that the note says
- **THEN** the system says that nothing changed

### Requirement: Filling in can be undone
The system SHALL let the user undo in one step everything that was filled in, until they change the form again or say that they have seen what was filled in. Turning to a highlighted value without changing it SHALL NOT end this.

#### Scenario: Undo
- **WHEN** the form was filled in and the user undoes it
- **THEN** the form is as it was before, with the note unchanged

#### Scenario: Undo after looking at a value
- **WHEN** the user taps a highlighted amount, doesn't change it, and undoes filling in
- **THEN** the form is as it was before, with the note unchanged

### Requirement: What the note doesn't say isn't made up
The system SHALL keep the form's value for what the note doesn't say. Where a time of day is needed and the note gives none, it SHALL choose one and mark it as chosen by the app.

#### Scenario: Number of times only
- **WHEN** the note of a new med says "1 tabletti 3 kertaa päivässä"
- **THEN** the form has three times with 1 tablet each, marked as chosen by the app

#### Scenario: Existing times
- **WHEN** a med is taken at 07:00 and 19:00 and its new note says "2 tablettia 2 kertaa päivässä"
- **THEN** the times stay 07:00 and 19:00, and both amounts become 2 tablets

#### Scenario: Name given by the user
- **WHEN** the form has a name and the note mentions another
- **THEN** the name stays as it is

### Requirement: Kept apart from other meds
When the note says to take the med before, or apart from, all other medicines, the system SHALL set it to be taken on its own, with the wait that the note gives. It SHALL NOT do so because of food, an empty stomach, or medicines that the note names.

#### Scenario: With a wait
- **WHEN** the note says "1 tabletti aamulla, tunti ennen muita lääkkeitä"
- **THEN** the med is set to be taken on its own, with other meds waiting 60 minutes, and this is among the changes shown

#### Scenario: Without a wait
- **WHEN** the note of a new med says "1 tabletti aamulla ennen muita lääkkeitä"
- **THEN** the med is set to be taken on its own, with the usual wait of 30 minutes

#### Scenario: Only about food
- **WHEN** the note says "1 tabletti aamulla tyhjään vatsaan, 30 min ennen aamiaista"
- **THEN** whether the med is taken on its own stays as it was

### Requirement: Answers that don't match the note are refused
The system SHALL refuse an amount or a clock time whose numbers aren't in the note, and an answer that doesn't make a valid schedule. It SHALL then leave the form as it was and say that the note couldn't be read.

#### Scenario: Amount from nowhere
- **WHEN** the note says "1 tabletti aamulla" and the engine answers 3 tablets in the morning
- **THEN** the form stays as it was and the system says that the note couldn't be read

### Requirement: Instructions the app can't set up
When the note describes a med taken only when needed, amounts or days that change over time, or no schedule, the system SHALL leave the schedule as it was and say why.

#### Scenario: When needed
- **WHEN** the note says "1 tabletti tarvittaessa särkyyn, enintään 3 kertaa vuorokaudessa"
- **THEN** no times are filled in, and the system says that the med is taken only when needed and that the app can't remind about such a med yet

#### Scenario: Changing amounts
- **WHEN** the note says "2 tablettia päivässä viikon ajan, sitten 1 tabletti päivässä"
- **THEN** no times are filled in, and the system says that the instructions change over time

### Requirement: Failures leave the form usable
If the service can't be reached, refuses the key, is busy, has no credit left or doesn't answer within 30 seconds, the system SHALL say which it was and leave the form as it was. The user SHALL be able to edit and save the med by hand at any time.

#### Scenario: Offline
- **WHEN** the phone has no connection and the user fills in from the note
- **THEN** the system says that there is no connection, and the med can be saved with its note

#### Scenario: Free model busy
- **WHEN** the free model is busy or the day's free requests are used
- **THEN** the system says so and offers to try again or to choose another model, and doesn't use another by itself

#### Scenario: No credit left
- **WHEN** a paid model is in use and the user's account has no credit left
- **THEN** the system says so, offers the way to add credit and to choose another model, and doesn't use another by itself

#### Scenario: Form left while waiting
- **WHEN** the user leaves the form before the engine has answered
- **THEN** the request is cancelled and its answer changes nothing

### Requirement: Only the note is sent
The system SHALL send only the text of the note to the connected service, and no other data about the user's meds. With a service that uses the app's own account, the request SHALL also have what proves that it comes from the app and from a signed-in user, and nothing else about the user. The form SHALL show which service the note goes to.

#### Scenario: What is sent
- **WHEN** the user fills in from the note of a med named "Thyroxine"
- **THEN** the request has the note's text, and not the med's name or its current schedule

### Requirement: Reminders don't depend on the service
Adding, editing and reminding about meds SHALL work without a connection and without the service.

#### Scenario: Never connected
- **WHEN** the user has never connected to the service
- **THEN** everything works except filling in from the note

### Requirement: Filled-in values are highlighted
The system SHALL highlight each value in the form that filling in from the note added or changed: the name, a clock time, an amount, the days, the last day, and being taken on its own with its wait. It SHALL NOT highlight a value that stayed as it was.

#### Scenario: New med
- **WHEN** the user has entered only a name and a note that says "1 tabletti aamulla ja 2 tablettia illalla 10 päivän ajan", and fills in the form
- **THEN** both times, both amounts and the last day are highlighted, and the name, the days and the first day aren't

#### Scenario: Only the amount is new
- **WHEN** a med has 1 tablet at 08:00 and its new note says 2 tablets in the morning
- **THEN** the amount is highlighted, and the time 08:00 isn't

#### Scenario: Time chosen by the app
- **WHEN** the note says how many times a day but not when, and the app chooses the times
- **THEN** the added times are highlighted, besides being marked as chosen by the app

#### Scenario: Nothing changed
- **WHEN** the form already has everything that the note says
- **THEN** nothing more is highlighted

### Requirement: A highlight lasts until the user turns to its value
A value SHALL stay highlighted until it gets the focus or the user taps or changes it, clears all highlights, undoes filling in, or leaves the form by saving or discarding. This SHALL NOT remove the highlight of another value. Filling in again SHALL keep the highlights of values that it doesn't change.

#### Scenario: Tapped and left as it is
- **WHEN** the user taps a highlighted clock time and closes the clock without choosing another
- **THEN** that time is no longer highlighted, and its amount still is

#### Scenario: Moved to with the keyboard
- **WHEN** the focus moves from one amount to the next, highlighted one
- **THEN** the next amount is no longer highlighted

#### Scenario: Already in the field
- **WHEN** the name has the focus while it is filled in
- **THEN** it is highlighted, until the user taps or changes it

#### Scenario: Value with several parts
- **WHEN** the days are highlighted and the user taps the number of days
- **THEN** the days and their number are no longer highlighted

#### Scenario: One value corrected
- **WHEN** two amounts were filled in and the user changes one of them
- **THEN** that amount is no longer highlighted, and the other still is

#### Scenario: Only scrolled past
- **WHEN** the user scrolls through the form, or a screen reader reads a highlighted value
- **THEN** it is still highlighted

#### Scenario: Filled in twice
- **WHEN** the form was filled in and the user fills it in again from the same note
- **THEN** the values from the first time that the user hasn't turned to are still highlighted, and the others aren't

#### Scenario: Undone
- **WHEN** the user undoes filling in
- **THEN** the highlights are as they were before it

#### Scenario: Phone turned, or app closed in the background
- **WHEN** some values are highlighted, and the user turns the phone, or comes back to the form after Android closed the app in the background
- **THEN** the same values are highlighted as before, and no others

#### Scenario: Opened again
- **WHEN** the user saves the med and opens it again
- **THEN** nothing is highlighted

### Requirement: Highlights don't depend on color alone
A highlighted value SHALL also have an icon, and screen readers SHALL say that it was filled in from the note. The list of what changed SHALL have the same color and icon.

#### Scenario: Screen reader
- **WHEN** a screen reader reads an amount that was filled in from the note
- **THEN** it says the amount, and that it was filled in from the note

#### Scenario: Value with a problem
- **WHEN** a highlighted value has a problem that keeps the med from being saved
- **THEN** the problem shows as it does without a highlight

### Requirement: All highlights can be cleared at once
The list of what was filled in SHALL have an action with which the user says that they have seen it. It SHALL clear every highlight in the form, those from earlier fillings included, and close the list. It SHALL NOT change any value.

#### Scenario: Got it
- **WHEN** the form was filled in and the user chooses "Got it"
- **THEN** nothing is highlighted, the list is gone, and every value is as it was filled in

### Requirement: Losing a highlight is shown
A highlight that goes away SHALL fade within half a second, and the user SHALL be able to use the form meanwhile. A highlight that appears SHALL be there at once. When the phone is set to remove animations, highlights SHALL go away at once too.

#### Scenario: Highlight fades
- **WHEN** the user taps a highlighted amount and types at once
- **THEN** the color and the icon fade, and everything typed is in the field

#### Scenario: Animations removed
- **WHEN** the phone is set to remove animations and the user taps a highlighted amount
- **THEN** its highlight is gone at once

### Requirement: Where a note was read is shown
When the service can read a note either online or on the phone, the system SHALL say after filling in which one it was, and if it was the phone because reading online failed, why.

#### Scenario: Read on the phone
- **WHEN** automatic reading is chosen, and a note is read on the phone for lack of a connection
- **THEN** the form says that it was read on the phone because there was no connection, and asks to check it as it does for every note

### Requirement: Notes aren't kept or trained on
A service that passes notes on to other companies SHALL be told not to use ones that keep the note or train on it. Before a service is chosen, the system SHALL say if it keeps notes for a time, such as to find misuse.

#### Scenario: Service that keeps notes for a time
- **WHEN** the user looks at Google Gemini before choosing it
- **THEN** the system says that Google keeps what is sent for a limited time to find misuse
