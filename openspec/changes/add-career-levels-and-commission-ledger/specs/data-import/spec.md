## MODIFIED Requirements

### Requirement: Import partners and articles
The company SHALL be able to import partner and article records from an Excel/CSV file, mapping file columns to system fields. For article imports the commit SHALL state explicitly whether the price columns contain net or gross prices; the import screen SHALL preselect gross for a mapped Austrian gross price header and net otherwise. Partner imports SHALL NOT contain a commission column; imported partners SHALL start at career level rank 1. Gross prices SHALL be converted to net per row and zone so that the stored gross price equals the file value. Rows without an AT tax rate use 20 percent; rows without PP or QP use 0.

#### Scenario: Successful import
- **WHEN** the company uploads a valid file and confirms the column mapping
- **THEN** the system creates the corresponding partner/article records and reports the number of accepted rows

#### Scenario: Imported partner level
- **WHEN** the company imports a partner file
- **THEN** every created partner holds rank 1 of the company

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
