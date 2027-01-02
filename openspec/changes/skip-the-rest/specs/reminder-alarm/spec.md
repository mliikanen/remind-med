## MODIFIED Requirements

### Requirement: Each med is answered separately
The system SHALL let the user mark each med in a reminder as taken or skipped. An answered med SHALL no longer be listed in the reminder. While more than one med is unanswered, the system SHALL offer one action that marks all of them as taken, and another, less prominent, that marks all of them as skipped. Both SHALL answer only the meds that were listed when the user chose it.

#### Scenario: Take all
- **WHEN** the user chooses to take all in a reminder with two unanswered meds
- **THEN** both are recorded as taken and the reminder ends

#### Scenario: Skip all
- **WHEN** the user chooses to skip all in a reminder with two unanswered meds
- **THEN** both are recorded as skipped and the reminder ends

#### Scenario: Mixed answers
- **WHEN** the user marks one med as taken and the other as skipped
- **THEN** each answer is recorded for its own med and the reminder ends

#### Scenario: The rest in one go
- **WHEN** a reminder has Iron, Magnesium and Zinc, and the user skips Iron and then chooses to take all
- **THEN** Iron is no longer listed after it is skipped, it stays recorded as skipped, and Magnesium and Zinc are recorded as taken

#### Scenario: One left
- **WHEN** a reminder has two meds and the user answers one of them
- **THEN** the other has its own answers, and there is no action for all
