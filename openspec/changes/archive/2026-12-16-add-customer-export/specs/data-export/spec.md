## ADDED Requirements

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
