## ADDED Requirements

### Requirement: Partner import name and address fields
Partner imports SHALL offer the mappable fields salutation, title before the name, first name (required), last name (required), title after the name, company name (optional) and „Straße und Hausnummer“ (required) instead of name, street and house number. An unknown salutation SHALL reject the row.

#### Scenario: Partner row with person fields
- **WHEN** a row has first name "Anna", last name "Berger", salutation "Frau" and street "Lindengasse 8"
- **THEN** the partner is created with these values and shown as "Anna Berger"

#### Scenario: Missing last name in file
- **WHEN** a partner row has no last name
- **THEN** the row is rejected with "Nachname fehlt."
