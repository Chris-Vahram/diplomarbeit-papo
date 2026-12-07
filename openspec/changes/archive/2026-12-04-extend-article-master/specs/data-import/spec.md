## MODIFIED Requirements

### Requirement: Import partners and articles
The company SHALL be able to import partner and article records from an Excel/CSV file, mapping file columns to system fields. For article imports the commit SHALL state explicitly whether the price columns contain net or gross prices; the import screen SHALL preselect net. Gross prices SHALL be converted to net per row and zone so that the stored gross price equals the file value. Rows without an AT tax rate use 20 percent; rows without PP or QP use 0.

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

## ADDED Requirements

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
