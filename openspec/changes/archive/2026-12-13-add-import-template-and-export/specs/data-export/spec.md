## ADDED Requirements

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
