## ADDED Requirements

### Requirement: Person of a confirmation
The system SHALL take the performing person from the login if the confirming partner login is personal, and SHALL otherwise require a typed name and mark the confirmation as not verified. The marker SHALL be visible to the company and the assigned partner only.

#### Scenario: Personal login
- **WHEN** a partner confirms an instruction with a personal login
- **THEN** the form shows the name without an input field and the case, the proof and the mails contain this name
- **AND** company and partner see „Mit persönlichem Login bestätigt“

#### Scenario: Login changed while the form was open
- **WHEN** the company names, renames or removes the login before the partner confirms
- **THEN** the confirmation is rejected, nothing is stored and the partner sees the current state

#### Scenario: Shared login
- **WHEN** a partner confirms with a login without a name
- **THEN** the typed name is stored and company and partner see „Person nicht nachgewiesen“
- **AND** the mail to the end customer contains the name without this marker

#### Scenario: Retry by another person
- **WHEN** two personal logins of the same partner send the same confirmation
- **THEN** the first one is stored and the second returns 409

#### Scenario: Retry after a name change
- **WHEN** the same personal login repeats its stored confirmation after the company corrected the name
- **THEN** the stored result with the old name is returned

#### Scenario: Older confirmation
- **WHEN** a case was confirmed before this change, even if the login is personal now
- **THEN** it is shown as not verified and its name stays unchanged
