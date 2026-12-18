# data-import Specification

## Purpose
Excel/CSV import of partners and articles with column mapping, controlled categories, tax-identity checks, bounded file size and a validation report.

## Requirements

### Requirement: XLSX header parsing does not shift columns on blank header cells
When parsing an uploaded XLSX file's header row, the system SHALL read every column position up to the sheet's last used column, including blank header cells, so a blank header cell does not shift the values of later columns into the wrong mapped field.

#### Scenario: Blank header cell mid-row
- **WHEN** an uploaded XLSX file has a blank header cell between two non-blank header cells
- **THEN** every column's data values are still associated with their correct original column position, not shifted left

### Requirement: Article import resolves controlled categories
Article import SHALL resolve a nonblank category name and a nonblank Fachbereich code against the importing company's active catalogs during commit. Unknown, inactive and other-company entries SHALL be rejected per row with German feedback and SHALL NOT create catalog entries. Blank optional values SHALL remain permitted. Assignments SHALL be protected against concurrent deactivation through persistence. Article identity and duplicate detection follow the article-number requirement.

#### Scenario: Known and unknown category rows
- **WHEN** an import contains valid rows with known categories and rows with unknown or inactive categories
- **THEN** valid rows are imported under the existing report contract and invalid category rows are rejected without creating categories

#### Scenario: Category changes after preview
- **WHEN** the selected category is renamed or deactivated after preview and before commit
- **THEN** commit validates current catalog state and reports a row error for an old or inactive name

#### Scenario: Deactivation races with commit
- **WHEN** category or Fachbereich deactivation and import commit execute concurrently
- **THEN** accepted assignments are protected through persistence and no new assignment commits using an already inactive entry

#### Scenario: Fachbereich code of another company
- **WHEN** a row names Fachbereich code "EL" that exists only in another company
- **THEN** the row is rejected as unknown code "EL"

#### Scenario: Same Fachbereich code in two companies
- **WHEN** companies A and B both have Fachbereich "EL" and company B imports a row with "EL"
- **THEN** the article is linked to company B's Fachbereich

### Requirement: Import partners and articles
The company SHALL be able to import partner and article records from an Excel/CSV file, mapping file columns to system fields. For article imports the commit SHALL state explicitly whether the price columns contain net or gross prices; the import screen SHALL preselect gross for a mapped Austrian gross price header and net otherwise. Partner commission percentages SHALL be between 0 and 100 inclusive. Gross prices SHALL be converted to net per row and zone so that the stored gross price equals the file value. Rows without an AT tax rate use 20 percent; rows without PP or QP use 0.

#### Scenario: Successful import
- **WHEN** the company uploads a valid file and confirms the column mapping
- **THEN** the system creates the corresponding partner/article records and reports the number of accepted rows

#### Scenario: Column mapping
- **WHEN** the company uploads a file with columns not matching field names
- **THEN** the system lets the company map each file column to a system field before importing

#### Scenario: Net price column converted
- **WHEN** a row has AT price 10.00 and tax rate 20 and the price columns are declared net
- **THEN** the article is stored with AT net price 10.00 and gross price 12.00

#### Scenario: Gross price kept exactly
- **WHEN** the price columns are declared gross and a row has AT price 12.99 and tax rate 20
- **THEN** the article is stored with AT net price 10.8250 and gross price 12.99

#### Scenario: Price type missing
- **WHEN** an article import commit does not state the price type
- **THEN** the request is rejected with "Bitte angeben, ob die Preise netto oder brutto sind." and nothing is imported

#### Scenario: Invalid tax rate in file
- **WHEN** a row contains an AT or DE tax rate outside the allowed set of its zone
- **THEN** the row is rejected and the report names the invalid tax rate

### Requirement: Import validation and reporting
The import SHALL validate each row and produce a report of accepted and rejected rows, without silently creating inconsistent or partially corrupt data.

#### Scenario: File with invalid rows
- **WHEN** an uploaded file contains rows with missing required fields
- **THEN** the system rejects those rows, imports the valid ones, and shows a report listing accepted and rejected rows with reasons

#### Scenario: Duplicate detection
- **WHEN** an uploaded file contains records that duplicate existing identifiers
- **THEN** the system flags the duplicates in the report and does not create conflicting records

### Requirement: Partner import validates tax identity consistently
Partner Excel/CSV import SHALL map tax country, type and value and apply the same normalization and validation as company REST management.

#### Scenario: Valid imported identifier
- **WHEN** a partner row maps all tax fields to a supported valid identifier
- **THEN** the accepted Partner record stores the normalized identifier

#### Scenario: Missing or invalid imported identifier
- **WHEN** a partner row omits part of the identifier or fails type-specific syntax validation
- **THEN** that row is rejected with a German reason in the import report

### Requirement: Import file size remains bounded after proof upload expansion
Partner and article import files SHALL be limited to 2 MiB and rejected before their complete contents are read into application memory. Raising the global multipart ceiling for 10 MiB trade proofs SHALL NOT permit larger import files.

#### Scenario: Oversized partner or article import
- **WHEN** a company uploads an import file larger than 2 MiB
- **THEN** the request is rejected without parsing or persisting rows

#### Scenario: Import within limit
- **WHEN** a valid import file is at most 2 MiB
- **THEN** existing preview, mapping, validation and commit behavior remains available

### Requirement: Article import fields
Article imports SHALL offer these mappable fields: article number (required), name, AT price, AT tax rate, DE price, DE tax rate, PP, QP, product group, description, availability, article category and Fachbereich (by code).

#### Scenario: Map extended fields
- **WHEN** a file has columns "Artikelnr", "PP" and "Fachbereich"
- **THEN** the company can map them to article number, PP and Fachbereich, and the imported article stores those values

### Requirement: Article import identity by article number
Article imports SHALL identify articles by article number, canonicalized exactly like manual entry. Text cells and formatted spreadsheet cells SHALL keep leading zeros. A row whose number repeats inside the file, already exists in the company or uses the reserved prefix "PAPO-" SHALL be rejected with its row number; import stays create-only and never updates an existing article. Two rows with the same name but different numbers SHALL both be accepted.

#### Scenario: Leading zeros from a spreadsheet
- **WHEN** an XLSX text cell contains "000123"
- **THEN** the article is stored with article number "000123"

#### Scenario: Number already exists
- **WHEN** a row has article number "000123" and the company already has that number
- **THEN** the row is rejected with "Artikelnummer bereits vorhanden" and the existing article is unchanged

#### Scenario: Duplicate inside the file
- **WHEN** rows 4 and 9 both have article number "AB-10"
- **THEN** row 9 is rejected as a duplicate of row 4

#### Scenario: Missing article number
- **WHEN** a row has no article number
- **THEN** the row is rejected with "Artikelnummer fehlt"

#### Scenario: Same name, different numbers
- **WHEN** two rows have the name "Schutzhelm" and the numbers "1001" and "1002"
- **THEN** both articles are created

### Requirement: Concurrent article imports
The duplicate check and the write of an article import SHALL be serialized per company with manual article saves. If the database still reports a number conflict, the whole commit SHALL be rolled back and reported as one retryable error, never as a partial import.

#### Scenario: Concurrent imports with an overlapping number
- **WHEN** two imports of the same company containing number "1001" are committed at the same time
- **THEN** one import creates "1001" and the other reports that row as "Artikelnummer bereits vorhanden" while its other valid rows are imported

#### Scenario: Unexpected database conflict
- **WHEN** the database rejects a number during commit despite the checks
- **THEN** no row of that commit is stored and the report says "Import abgebrochen: Eine Artikelnummer wurde gleichzeitig vergeben. Bitte erneut importieren."

### Requirement: Partner import name and address fields
Partner imports SHALL offer the mappable fields salutation, title before the name, first name (required), last name (required), title after the name, company name (optional) and „Straße und Hausnummer“ (required) instead of name, street and house number. An unknown salutation SHALL reject the row.

#### Scenario: Partner row with person fields
- **WHEN** a row has first name "Anna", last name "Berger", salutation "Frau" and street "Lindengasse 8"
- **THEN** the partner is created with these values and shown as "Anna Berger"

#### Scenario: Missing last name in file
- **WHEN** a partner row has no last name
- **THEN** the row is rejected with "Nachname fehlt."

### Requirement: Downloadable import template
The company SHALL download, for partners and for articles, an XLSX import template. Its first sheet SHALL contain only the header row with all import column labels; a second sheet SHALL describe every column with required flag, description of the accepted format and values, and an example. The filled first sheet SHALL be importable without changing the column mapping.

#### Scenario: Download partner template
- **WHEN** a company user downloads the partner template
- **THEN** the file has a sheet „Daten“ with one header row containing every partner import label and a sheet „Spalten“ with one row per column

#### Scenario: Template re-imports
- **WHEN** the company fills one data row in the article template and uploads it
- **THEN** the preview maps every column automatically and the row is valid

#### Scenario: No example data imported
- **WHEN** the company uploads the unchanged template
- **THEN** the import contains no data rows

#### Scenario: Partner role
- **WHEN** a partner requests a template
- **THEN** access is denied

#### Scenario: Leading zeros kept
- **WHEN** the company enters article number `000123` in the article template and imports it
- **THEN** the article is stored with number `000123`

### Requirement: Imported internal image references are linked
An article import row with an internal image reference of the own company SHALL link the image the same way as the article form.

#### Scenario: Internal image reference
- **WHEN** an article row references `/product-images/{id}` of an image of the own company
- **THEN** the created article is linked to that image

### Requirement: Net price columns are not imported as gross
An article import with price type gross SHALL be rejected when a mapped price column header contains „netto“. A net import SHALL be rejected for mapped „brutto“ columns.

#### Scenario: Export imported as gross
- **WHEN** the company imports an article export with „Bruttopreise“ selected
- **THEN** the commit is rejected and no article is created

#### Scenario: Gross price mapped as net
- **WHEN** a mapped AT or DE header contains „brutto“ and the user selects net
- **THEN** the commit is rejected without creating articles

### Requirement: Import article classifications
Article import SHALL accept optional columns “Besitz qualifiziert” and “Einschulung erforderlich” with values Offen, Ja, Nein or empty. It SHALL preserve the values independently, validate ownership qualification with an active company Fachbereich and reject invalid cells as row errors.

#### Scenario: Explicit values
- **WHEN** a valid new article row has both columns with explicit independent choices
- **THEN** the resulting article stores each choice independently

#### Scenario: Legacy file
- **WHEN** either optional column is missing or empty
- **THEN** the corresponding value remains unclassified

#### Scenario: Qualified without Fachbereich
- **WHEN** Besitz qualifiziert is Ja and the row has no active local Fachbereich
- **THEN** the row is rejected and no article is created

#### Scenario: Invalid choice
- **WHEN** a classification cell has an unknown nonblank value
- **THEN** the row is rejected and other valid rows can be imported
