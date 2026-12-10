# postal-address Specification

## Purpose

One-line street with house number plus postal code, city and country for every postal address (partners, end customers, shop).

## Requirements

### Requirement: One-line street with house number
Every postal address (partner, portal end customer, shop checkout, shop customer account) SHALL consist of "Straße und Hausnummer" as one required text field, postal code, city and country. The street field SHALL be trimmed and at most 255 characters. Forms SHALL label it „Straße und Hausnummer“; APIs SHALL accept and return it as `street` without a separate house number.

#### Scenario: Address saved in one field
- **WHEN** a partner saves an end customer with street "Hauptstraße 12/3"
- **THEN** the address shows "Hauptstraße 12/3, 4020 Linz, Österreich"

#### Scenario: Missing street
- **WHEN** an address is submitted without „Straße und Hausnummer“
- **THEN** the save is rejected with "Straße und Hausnummer ist erforderlich."

### Requirement: Existing addresses joined on migration
On every startup the system SHALL join street and house number of addresses that still have a separate house number into the one-line street ("Straße Hausnummer") and clear the separate value. The migration SHALL be idempotent and touch only such rows.

#### Scenario: Demo address migrated
- **WHEN** the application starts with an address street "Lindengasse" and house number "8"
- **THEN** the address street is "Lindengasse 8" and no separate house number remains

#### Scenario: Address written by an older version
- **WHEN** an older version stores a new address with a separate house number after a rollback
- **THEN** the next startup of this version joins it the same way
