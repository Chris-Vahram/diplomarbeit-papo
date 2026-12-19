## MODIFIED Requirements

### Requirement: Export order list as CSV
The company SHALL be able to export the full order list of its own company as a downloadable CSV file, including per-order commission columns. For orders with movements the commission SHALL be their sum and the percentage column SHALL stay empty; for legacy orders the stored percentage and value SHALL be used. A commission status column SHALL mark movement-based values as „vorläufig“ and stay empty for legacy orders.

#### Scenario: Company exports orders
- **WHEN** the company triggers the order CSV export
- **THEN** the system returns a CSV file containing all orders of the own company with date, partner, Kunde, order value, commission percentage (legacy orders only), commission value, commission status („vorläufig“ for movement-based values), and status

#### Scenario: Other company's orders absent
- **WHEN** company B exports orders while company A has orders
- **THEN** the file contains no row of company A

### Requirement: Export commission list as CSV
The company SHALL be able to export the commission list of its own company as a downloadable CSV file with one row per commission movement and one row per legacy commission record.

#### Scenario: Company exports commission
- **WHEN** the company triggers the commission CSV export
- **THEN** the system returns a CSV file with one row per movement of the own company (date, partner, order reference, kind, PP, QP, rate, amount, status, reason) and one row per legacy record with kind „Altbestand“, its basis, percentage and value

#### Scenario: Pool not included
- **WHEN** the company has pool bookings
- **THEN** the commission export contains no pool rows

#### Scenario: Other company's commission absent
- **WHEN** company B exports commission while company A has records
- **THEN** the file contains no row of company A

### Requirement: Export partners and articles
The company SHALL export the partners and the articles of its own company as XLSX files in the layout of the import template. All data cells SHALL be text cells; the columns SHALL be the import column labels in import order (price columns named „Nettopreis AT“/„Nettopreis DE“) and the values SHALL use the import format (net prices with decimal comma, `ja`/`nein`, accepted codes).

#### Scenario: Export articles
- **WHEN** the company exports articles
- **THEN** the file contains one row per own article with article number, name, „Nettopreis AT“ with decimal comma, tax rate, product group and the further import columns

#### Scenario: Export partners
- **WHEN** the company exports partners
- **THEN** the file contains one row per own partner with partner number, name fields, one-line street, tax identifier, current career level and active flag as `ja`/`nein`; the career level column is informative and is not imported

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
