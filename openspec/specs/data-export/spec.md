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
The company SHALL be able to export the full order list of its own company as a downloadable CSV file, including per-order commission columns. For orders with movements the commission SHALL be their sum and the percentage column SHALL stay empty; for legacy orders the stored percentage and value SHALL be used. A commission status column SHALL mark movement-based values as „vorläufig“ and stay empty for legacy orders. A column „Art“ SHALL contain „Eigenbestellung“ or „Kundenbestellung“, and a column „Eigenrabatt“ SHALL contain the discount amount of own orders (sum of undiscounted minus discounted net line totals) and stay empty otherwise.

#### Scenario: Company exports orders
- **WHEN** the company triggers the order CSV export
- **THEN** the system returns a CSV file containing all orders of the own company with date, partner, Kunde, order value, commission percentage (legacy orders only), commission value, commission status („vorläufig“ for movement-based values), status, Art and Eigenrabatt

#### Scenario: Other company's orders absent
- **WHEN** company B exports orders while company A has orders
- **THEN** the file contains no row of company A

#### Scenario: Own order in export
- **WHEN** an own order with net total 40.00 after a discount of 10.00 is exported
- **THEN** its row has Art „Eigenbestellung“, Eigenrabatt 10,00 and commission 0,00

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

### Requirement: Company export of current customer master data

The export SHALL require an authenticated company account bound to the current company. It SHALL use only the approved set of customer origins, DOI states, partner states and columns. Unlisted combinations SHALL be excluded. It SHALL NOT expose other tenants, deleted records, internal identifiers, tokens or consent records.

#### Scenario: Mixed tenant data
- **WHEN** a company downloads the workbook with eligible records from two of its partners and a foreign company has records with matching partner numbers
- **THEN** each eligible local customer appears once and no foreign customer appears anywhere in the workbook

#### Scenario: Unauthorised download
- **WHEN** an anonymous caller, a partner or an unbound company user requests the export
- **THEN** the server returns 401 for anonymous callers and 403 for the other callers without a workbook

#### Scenario: Revoked account
- **WHEN** a previously authorised user requests the file after the company binding is revoked
- **THEN** the response is 403 without a workbook

#### Scenario: Conflicting company information
- **WHEN** a user bound to A sends a header or host naming B
- **THEN** the workbook contains only eligible records belonging to A

#### Scenario: DOI cleanup pending
- **WHEN** an OFFEN record is past its deadline or an expired record is due for deletion before the scheduled cleanup runs
- **THEN** the export omits the row even if its contact data is still stored and leaves the record unchanged

#### Scenario: Excluded records
- **WHEN** an export includes a partner with customers outside the approved selection or with only a deletion log
- **THEN** those customers contribute no data, including data from earlier orders

#### Scenario: Customer corrected after ordering
- **WHEN** an eligible customer's address has changed since an order
- **THEN** the export uses the current approved fields once regardless of order count and leaves order data unchanged

### Requirement: Safe end-customer workbook download

The approved company action SHALL download PAPO-Endkunden.xlsx as a non-cacheable XLSX attachment with one sheet „Daten“, German headers and literal text cells for user data. Generation failures SHALL show a German error without saving a partial file.

#### Scenario: Spreadsheet-sensitive values
- **WHEN** approved values contain leading zeros, a plus sign, umlauts or formula-like text
- **THEN** the workbook preserves those values as text without formulas or external links

#### Scenario: Empty selection
- **WHEN** no eligible customers exist
- **THEN** the sheet contains only the approved header row

#### Scenario: Download fails
- **WHEN** workbook creation fails
- **THEN** the company sees a German error and no file is offered

### Requirement: Filtered selection of confirmed portal customers

The company header action SHALL submit the matching customer IDs across all pages via POST /api/company/customers/export. The server SHALL independently intersect them with current PORTAL and BESTAETIGT records of the authenticated company, including confirmed legacy records and inactive partners. It SHALL export only partner number, customer type, company, salutation, first and last names, email, phone, current billing and optional delivery addresses (street with house number, postal code, city and country), language, creation date and DOI status.

#### Scenario: Search and filters across pages
- **WHEN** search and partner, origin or confirmation filters narrow the table to multiple pages
- **THEN** all matching eligible rows are selected once across pages and unmatched IDs are omitted

#### Scenario: Stale or manipulated selection
- **WHEN** a caller includes foreign, deleted, duplicate, SHOP, OFFEN or ABGELAUFEN IDs
- **THEN** only distinct eligible local records are returned, ordered by partner number then customer ID

#### Scenario: Confirmed legacy record
- **WHEN** a confirmed customer of an inactive partner lacks creation date, telephone or delivery address
- **THEN** the row is included with blank missing cells and unchanged country text

#### Scenario: Missing selection
- **WHEN** the ID list is missing or invalid
- **THEN** the server rejects the request without a file

#### Scenario: Ambiguous customer ID
- **WHEN** an ID is a fractional number, a string or a boolean
- **THEN** the request fails with 400 instead of coercing a value into another customer's ID

#### Scenario: Unexpected response
- **WHEN** the server returns HTML, no content or an empty Excel response
- **THEN** the company sees a German error and no file is offered

#### Scenario: Reload during download
- **WHEN** the list is reloaded while a download is in progress
- **THEN** the button stays disabled until the current list is ready and the download has finished

### Requirement: Own customers in the customer export
The company export of customer master data SHALL mark own customers with origin „Eigenbedarf“. The filtered selection of confirmed portal customers SHALL NOT include own customers.

#### Scenario: Customer workbook
- **WHEN** the company exports current customer master data
- **THEN** own customers appear with origin „Eigenbedarf“ and are absent from the confirmed-portal-customer selection

### Requirement: Export article classifications
The company article template SHALL include and describe both optional classification columns. The article export SHALL contain text Offen, Ja or Nein reflecting their independent stored values, using the corresponding import headers.

#### Scenario: Round trip
- **WHEN** a company exports an article and imports its row with a new number and valid Fachbereich
- **THEN** both classification values remain unchanged
