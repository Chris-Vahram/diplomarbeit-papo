# data-export Specification

## Purpose
Authenticated CSV export of orders and commissions in German number and date format, Excel-compatible encoding, and protection against formula injection.

## Requirements

### Requirement: German number and date format in CSV exports
Exported CSV files SHALL write money values with a decimal comma (no thousands grouping) and dates as `dd.MM.yyyy`, so German-locale spreadsheet software parses them as numbers and dates rather than text.

#### Scenario: Money value in export
- **WHEN** an order or commission CSV row contains a money value
- **THEN** it is written with a decimal comma (e.g. `12,30`) and German-locale Excel can sum the column

#### Scenario: Date in export
- **WHEN** an order CSV row contains the order date
- **THEN** it is written as `dd.MM.yyyy` (e.g. `05.07.2026`)

### Requirement: Export order list as CSV
The company SHALL be able to export the full order list of its own company as a downloadable CSV file, including per-order commission columns.

#### Scenario: Company exports orders
- **WHEN** the company triggers the order CSV export
- **THEN** the system returns a CSV file containing all orders of the own company with date, partner, Kunde, order value, commission percentage, commission value, and status

#### Scenario: Other company's orders absent
- **WHEN** company B exports orders while company A has orders
- **THEN** the file contains no row of company A

### Requirement: Export commission list as CSV
The company SHALL be able to export the commission-record list of its own company as a downloadable, commission-focused CSV file containing only orders that have a commission record.

#### Scenario: Company exports commission records
- **WHEN** the company triggers the commission CSV export
- **THEN** the system returns a CSV file with one row per commission record of the own company: partner, order reference, calculation basis (order value), commission percentage used, and commission value

#### Scenario: Orders without commission record excluded
- **WHEN** an order exists without a linked commission record
- **THEN** the commission export does not contain a row for it

#### Scenario: Other company's commission absent
- **WHEN** company B exports commission records while company A has records
- **THEN** the file contains no row of company A

### Requirement: CSV encoding
Exported CSV files SHALL correctly render German special characters (ä, ö, ü, ß) when opened in common spreadsheet software (Excel, German locale).

#### Scenario: Export contains umlauts
- **WHEN** an exported row contains a partner or Kunde name with ä/ö/ü/ß
- **THEN** the CSV file displays those characters correctly when opened in a spreadsheet application

### Requirement: Authenticated export download
Export downloads SHALL be authenticated with the user's session token and restricted to the company role.

#### Scenario: Partner cannot export
- **WHEN** a partner-role user requests an export endpoint
- **THEN** the system rejects the request

### Requirement: CSV export neutralizes formula injection
Exported CSV cell values that originate from user-controlled text (partner name, Kunde name, and similar free-text fields) SHALL be neutralized against spreadsheet formula injection: a value whose first character is `=`, `+`, `-`, or `@` is prefixed with a leading apostrophe so spreadsheet software treats it as text rather than a formula.

#### Scenario: Partner name begins with an equals sign
- **WHEN** an exported CSV row contains a partner or Kunde name beginning with `=`, `+`, `-`, or `@`
- **THEN** the written cell is prefixed so that German-locale Excel displays it as literal text and does not evaluate it as a formula

#### Scenario: Normal name is unchanged
- **WHEN** an exported CSV row contains an ordinary name (no leading formula character)
- **THEN** the cell value is written unchanged apart from existing quoting/encoding rules

### Requirement: Export partners and articles
The company SHALL export the partners and the articles of its own company as XLSX files in the layout of the import template. All data cells SHALL be text cells; the columns SHALL be the import column labels in import order (price columns named „Nettopreis AT“/„Nettopreis DE“) and the values SHALL use the import format (net prices with decimal comma, `ja`/`nein`, accepted codes).

#### Scenario: Export articles
- **WHEN** the company exports articles
- **THEN** the file contains one row per own article with article number, name, „Nettopreis AT“ with decimal comma, tax rate, product group and the further import columns

#### Scenario: Export partners
- **WHEN** the company exports partners
- **THEN** the file contains one row per own partner with partner number, name fields, one-line street, tax identifier, commission and active flag as `ja`/`nein`

#### Scenario: Re-import of an edited export
- **WHEN** the company changes the number of one exported article and imports the file with net prices
- **THEN** a new article with identical net prices, name and leading zeros is created

#### Scenario: Formula-like text
- **WHEN** an exported name starts with `=`
- **THEN** it is stored as a text cell and re-imports unchanged

#### Scenario: Other company's data absent
- **WHEN** company B exports partners or articles while company A has records
- **THEN** the file contains no row of company A

#### Scenario: Partner role
- **WHEN** a partner requests a partner or article export
- **THEN** access is denied
