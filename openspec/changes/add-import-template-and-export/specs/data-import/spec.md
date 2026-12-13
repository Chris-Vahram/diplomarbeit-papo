## ADDED Requirements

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

### Requirement: CSV import keeps text exactly
The CSV import SHALL follow RFC 4180 (quotes doubled, no escape character) and SHALL remove exactly one leading apostrophe when it is followed by `=`, `+`, `-` or `@`, so values written by the PAPO export re-import unchanged.

#### Scenario: Special characters round trip
- **WHEN** an exported partner with name `Müller\Schütz "Nord"; Süd` and phone `+43 1 234` is imported again after changing the partner number
- **THEN** the new partner has exactly the same name and phone

### Requirement: Net price columns are not imported as gross
An article import with price type gross SHALL be rejected when a mapped price column header contains „netto“.

#### Scenario: Export imported as gross
- **WHEN** the company imports an article export with „Bruttopreise“ selected
- **THEN** the commit is rejected and no article is created
