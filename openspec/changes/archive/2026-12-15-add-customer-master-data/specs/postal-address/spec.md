## MODIFIED Requirements

### Requirement: One-line street with house number
Every postal address (partner, portal end customer, shop checkout, shop customer account) SHALL consist of "Straße und Hausnummer" as one required text field, postal code, city and country. The street field SHALL be trimmed and at most 255 characters. APIs SHALL accept and return it as `street` without a separate house number. Forms SHALL label it „Straße und Hausnummer“, except the portal end-customer form: it SHALL offer the two required inputs „Straße“ and „Hausnummer“ side by side, SHALL join them with one space into `street`, and SHALL split a stored street at the first word that starts with a digit when editing (without such a word, everything goes into „Straße“).

#### Scenario: Address saved in one field
- **WHEN** a partner saves an end customer with street "Hauptstraße" and house number "12/3"
- **THEN** the address shows "Hauptstraße 12/3, 4020 Linz, Österreich"

#### Scenario: Stored street split for editing
- **WHEN** a partner edits an end customer with street "Am Berg 3a/Stiege 2"
- **THEN** the form shows „Straße“ "Am Berg" and „Hausnummer“ "3a/Stiege 2", and saving unchanged keeps "Am Berg 3a/Stiege 2"

#### Scenario: Missing house number in the end-customer form
- **WHEN** a partner saves the end-customer form without „Hausnummer“
- **THEN** the form prevents submission with „Bitte eine Hausnummer angeben.“

#### Scenario: Missing street
- **WHEN** an address is submitted without „Straße und Hausnummer“
- **THEN** the save is rejected with "Straße und Hausnummer ist erforderlich."
