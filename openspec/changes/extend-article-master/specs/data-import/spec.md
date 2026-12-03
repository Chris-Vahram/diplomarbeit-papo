## MODIFIED Requirements

### Requirement: Import partners and articles
The company SHALL be able to import partner and article records from an Excel/CSV file, mapping file columns to system fields. For article imports the company SHALL declare whether the price columns contain net or gross prices; the default SHALL be net, and gross prices SHALL be converted to net per row. Rows without an AT tax rate use 20 percent; rows without PP or QP use 0.

#### Scenario: Successful import
- **WHEN** the company uploads a valid file and confirms the column mapping
- **THEN** the system creates the corresponding partner/article records and reports the number of accepted rows

#### Scenario: Column mapping
- **WHEN** the company uploads a file with columns not matching field names
- **THEN** the system lets the company map each file column to a system field before importing

#### Scenario: Net price column converted
- **WHEN** a row has AT price 10.00 and tax rate 20 and the price columns are declared net
- **THEN** the article is stored with AT net price 10.00 and gross price 12.00

#### Scenario: Gross price column converted
- **WHEN** the company declares the price columns as gross and a row has AT price 12.00 and tax rate 20
- **THEN** the article is stored with AT net price 10.00

#### Scenario: Invalid tax rate in file
- **WHEN** a row contains an AT or DE tax rate outside the allowed set of its zone
- **THEN** the row is rejected and the report names the invalid tax rate

#### Scenario: Unknown Fachbereich code
- **WHEN** a row names a Fachbereich code that does not exist or is inactive in the company
- **THEN** the row is rejected and the report names the code

## ADDED Requirements

### Requirement: Article import fields
Article imports SHALL offer these mappable fields: article number (required), name, AT price, AT tax rate, DE price, DE tax rate, PP, QP, product group, description, availability, article category and Fachbereich (by code).

#### Scenario: Map extended fields
- **WHEN** a file has columns "Artikelnr", "PP" and "Fachbereich"
- **THEN** the company can map them to article number, PP and Fachbereich, and the imported article stores those values

### Requirement: Article import identity by article number
Article imports SHALL identify articles by article number, canonicalized like manual entry (trimmed, compared case-insensitively). Text cells and formatted spreadsheet cells SHALL keep leading zeros. A row whose number repeats inside the file or already exists in the company SHALL be rejected with its row number; import stays create-only and never updates an existing article. Two rows with the same name but different numbers SHALL both be accepted.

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
