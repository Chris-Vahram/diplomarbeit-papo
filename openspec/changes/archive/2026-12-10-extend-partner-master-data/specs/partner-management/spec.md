## ADDED Requirements

### Requirement: Partner person name fields
A partner SHALL store salutation (optional: Herr, Frau, Divers), title before the name (optional, at most 50 characters), first name (required), last name (required), title after the name (optional, at most 50 characters) and an optional company name. The company partner form SHALL show these fields in this order; the company name field SHALL be labelled „Firmenname (optional)“.

#### Scenario: Create partner as a person
- **WHEN** the company creates a partner with salutation Frau, title "Mag.", first name "Anna", last name "Berger" and no company name
- **THEN** the partner is stored with these values

#### Scenario: Missing first or last name
- **WHEN** the company saves a partner without first name or last name
- **THEN** the save is rejected with "Vorname ist erforderlich." or "Nachname ist erforderlich."

#### Scenario: Invalid salutation
- **WHEN** a request contains salutation "Dr."
- **THEN** the save is rejected with "Bitte eine gültige Anrede wählen."

### Requirement: Partner display name
Wherever a partner is named (company and partner portal, orders, e-mails, CSV export, partner shop, DOI confirmation page), the system SHALL show the company name if one is set, otherwise the title before the name, first name, last name and, separated by a comma, the title after the name. The partner list search SHALL match company name, first name and last name.

#### Scenario: Company name wins
- **WHEN** a partner has company name "Elektro Huber GmbH" and person "Hans Huber"
- **THEN** lists and orders show "Elektro Huber GmbH"

#### Scenario: Person with titles
- **WHEN** a partner has no company name, title before "Dr.", first name "Eva", last name "Moser" and title after "MSc"
- **THEN** the partner is shown as "Dr. Eva Moser, MSc"

#### Scenario: Search by last name
- **WHEN** the company searches the partner list for "moser"
- **THEN** the partner "Dr. Eva Moser, MSc" is found

### Requirement: Existing partners migrated to person fields
On migration, every existing partner SHALL keep its previous name as company name; partners without last name SHALL get the previous name as last name. The first name stays empty until the company edits the partner, and saving the partner then requires it.

#### Scenario: Demo partner migrated
- **WHEN** the application starts with a partner named "Elektro Huber GmbH" without person fields
- **THEN** its company name and last name are "Elektro Huber GmbH" and it is still shown as "Elektro Huber GmbH"
