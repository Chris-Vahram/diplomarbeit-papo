## ADDED Requirements

### Requirement: Export partners and articles as CSV
The company SHALL export the partners and the articles of its own company as CSV files. The columns SHALL be the import column labels in import order (price columns named „Nettopreis AT“/„Nettopreis DE“) and the values SHALL use the import format (net prices with decimal comma, `ja`/`nein`, accepted codes), with the existing encoding and formula neutralization rules.

#### Scenario: Export articles
- **WHEN** the company exports articles
- **THEN** the file contains one row per own article with article number, name, „Nettopreis AT“ with decimal comma, tax rate, product group and the further import columns

#### Scenario: Export partners
- **WHEN** the company exports partners
- **THEN** the file contains one row per own partner with partner number, name fields, one-line street, tax identifier, commission and active flag as `ja`/`nein`

#### Scenario: Other company's data absent
- **WHEN** company B exports partners or articles while company A has records
- **THEN** the file contains no row of company A

#### Scenario: Partner role
- **WHEN** a partner requests a partner or article export
- **THEN** access is denied
