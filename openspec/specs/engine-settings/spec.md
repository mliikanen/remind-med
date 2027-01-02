# engine-settings Specification

## Purpose

Connects the app to a service that reads notes with as little setting up as possible, and leaves what it costs and when it is used to the user.

## Requirements

### Requirement: Connecting happens when it is first needed
When the user first asks to fill in from a note, the system SHALL say what will be sent and to whom, and let the user connect in the service's own way: by signing in to it in the browser, by entering a key, or by choosing how notes are read if it uses the app's own account. After that it SHALL return to the same form, let the user choose a model, and fill the form in, without asking for anything else.

#### Scenario: First note
- **WHEN** the user asks to fill in from a note for the first time, signs in, approves and chooses a model
- **THEN** the form is open with everything entered before, and is filled in from the note

#### Scenario: Next note
- **WHEN** the user is connected, has chosen a model and asks to fill in from a note
- **THEN** it is filled in without signing in or choosing again

#### Scenario: Not approved
- **WHEN** the user returns from the browser without approving
- **THEN** nothing is sent, and the form is as it was

#### Scenario: App ended meanwhile
- **WHEN** Android ends the app while the user is in the browser
- **THEN** the form is still there with its note when the user returns, and connecting can be finished or started again

#### Scenario: Service that uses the app's account
- **WHEN** the user chooses a service that reads notes with the Google account they are signed in with
- **THEN** the system says that the note goes to Google's Gemini, and asks for no other sign-in or key

### Requirement: Nothing is sent before connecting
The system SHALL NOT send a note anywhere until the user has connected to the service.

#### Scenario: First use
- **WHEN** the app is installed
- **THEN** it isn't connected, and nothing is sent

### Requirement: Only an expected sign-in is accepted
The system SHALL accept a return from the browser only for a sign-in that it started itself and that hasn't been finished or expired.

#### Scenario: Unexpected return
- **WHEN** another app or page opens the address for returning without a sign-in having been started
- **THEN** nothing changes

### Requirement: The user chooses the model
No model SHALL be chosen until the user chooses one: the system SHALL NOT have a default model, and SHALL NOT preselect one. It SHALL NOT send a note without a chosen model. It SHALL show for each model whether it is free or about what a note costs. It SHALL NOT ever change the model by itself, to a paid or a free one. A choice that the service itself offers as automatic SHALL be made by the user like any other, and SHALL say beforehand what it changes between.

#### Scenario: Nothing chosen
- **WHEN** the user has connected but left without choosing a model, and asks to fill in from a note
- **THEN** nothing is sent, and the system asks them to choose a model, with none preselected

#### Scenario: Only one model offered
- **WHEN** only one model is offered
- **THEN** it isn't chosen until the user chooses it

#### Scenario: Paid model
- **WHEN** the user chooses a paid model
- **THEN** they have seen about what a note costs, and the next note is read by it

#### Scenario: Chosen model discontinued
- **WHEN** the service answers that the chosen model has been discontinued
- **THEN** the choice stays as it was, and the system says by name which model is gone and guides the user to choose another

#### Scenario: Update with other models
- **WHEN** an update of the app adds models, removes others or changes their order
- **THEN** the user's choice is as it was, and is still none if they hadn't chosen

#### Scenario: Automatic reading
- **WHEN** the user looks at the automatic way of reading before choosing it
- **THEN** it says when notes are read online and when on the phone, and it isn't preselected

### Requirement: Models are grouped by how suitable they are
The system SHALL show first the models that passed the app's own evaluation. It SHALL let the user also choose others that the service has, grouped from more to less suitable, and SHALL say for each group what is known about it. It SHALL NOT present an untested model as tested. It SHALL leave out models that can't meet the demands on the answer's format and on privacy.

#### Scenario: Choosing the first time
- **WHEN** the user chooses a model for the first time
- **THEN** the tested ones are shown, and the others can be opened from there

#### Scenario: Untested model
- **WHEN** the user has chosen an untested model and fills in from a note
- **THEN** the form is filled in, and the system says that the model is untested and asks to check the result with extra care

#### Scenario: Model that failed the evaluation
- **WHEN** the user chooses a model that failed the app's evaluation
- **THEN** the system says why it isn't recommended, and uses it only if the user confirms

#### Scenario: Ways of reading instead of models
- **WHEN** the user chooses between the ways of reading that a service has
- **THEN** there are no groups, the service's description says what is known about them, and the choice is taken without a confirmation

#### Scenario: Model about to end
- **WHEN** the service has announced when a model ends
- **THEN** the list shows the date

#### Scenario: No connection
- **WHEN** the list is opened without a connection
- **THEN** the evaluated models are shown, and the system says that prices and other models couldn't be loaded

### Requirement: A service that can't be used says why
When the service answers that the chosen model is discontinued, that no company meets the demands on privacy for it, that the key is refused or that there is no credit, the settings SHALL show the service as not usable, with the name of the chosen model and the reason, until a later answer shows that it works or the user changes what was wrong. The system SHALL learn this from the answers to the user's own requests, and SHALL NOT check for it before filling in from a note.

#### Scenario: Discontinued model in the settings
- **WHEN** filling in from a note failed because the chosen model is discontinued, and the user opens the settings later, also after restarting the app or without a connection
- **THEN** the service is shown as not usable, with the name that the model had when it was chosen and the reason

#### Scenario: Another model chosen
- **WHEN** the user chooses another model after that
- **THEN** the service is no longer shown as not usable

#### Scenario: Credit added
- **WHEN** there was no credit, the user has added some, and fills in from a note
- **THEN** the note is sent as usual, and the service is no longer shown as not usable

#### Scenario: Passing trouble
- **WHEN** the model is busy or there is no connection
- **THEN** the form says so, and the settings don't show the service as not usable

### Requirement: The user can disconnect
The system SHALL let the user disconnect, which deletes the key from the phone, and SHALL tell where the key can be removed from the service.

#### Scenario: Disconnected
- **WHEN** the user disconnects
- **THEN** notes are no longer sent, and filling in from a note asks to connect again

#### Scenario: Key removed from the service
- **WHEN** the service refuses the key
- **THEN** the system says so and offers to connect again

#### Scenario: Service that uses the app's account
- **WHEN** the user stops using a service that reads notes with the app's own account
- **THEN** notes are no longer sent or read, and the user stays signed in to their account

### Requirement: Keys stay on the phone
The system SHALL store keys encrypted with a key held by the phone's secure hardware where it has one. It SHALL NOT include them in backups, in transfers to another phone, or in the app's logs, SHALL NOT show them, and SHALL send a key only to its own service.

#### Scenario: New phone
- **WHEN** the user moves to a new phone
- **THEN** the key isn't there, and the app asks to connect when it is next needed

#### Scenario: Key that can't be read
- **WHEN** a saved key can no longer be decrypted
- **THEN** the system treats it as missing and asks to connect again

### Requirement: Choices appear only when there are any
If more than one service is offered, the settings SHALL let the user choose between them and connect each in its own way, by signing in, by entering a key, or with the app's own account. With only one, they SHALL NOT ask about services.

#### Scenario: One service
- **WHEN** only one service is offered
- **THEN** neither the settings nor the form asks the user to choose a service

#### Scenario: Service with a pasted key
- **WHEN** a service without a sign-in is offered and the user chooses it
- **THEN** the settings ask for its key, and say where to get one

#### Scenario: Update adds a service
- **WHEN** the user is connected to the only service there was, and an update adds another
- **THEN** the earlier service and its model stay chosen, and notes are read as before
