## MODIFIED Requirements

### Requirement: Company manages products
The company SHALL be able to create, view, edit, and manage products/articles centrally. Each article SHALL store at least article number, name, AT net price with tax rate, PP, QP, product group, description and availability status, and optionally a DE net price with tax rate, article category, Fachbereich and image reference.

#### Scenario: Create product
- **WHEN** the company submits an article with article number, name, AT net price, tax rate, PP, QP, product group, description and availability
- **THEN** the system stores the article and shows a success confirmation

#### Scenario: Edit product price
- **WHEN** the company changes an article's net price or tax rate
- **THEN** the system saves the new values as the single central price used everywhere; existing orders keep their snapshots

### Requirement: Product validation
The system SHALL validate required article fields before saving and SHALL reject an article number that already exists for another article of the same company, with an understandable German message.

#### Scenario: Missing required product field
- **WHEN** the company saves an article with a required field empty
- **THEN** the system rejects the save and shows an understandable validation message

#### Scenario: Duplicate article number
- **WHEN** the company saves an article with article number "000123" while another article of the same company has "000123"
- **THEN** the system rejects the save with "Diese Artikelnummer ist bereits vergeben."

## ADDED Requirements

### Requirement: Visible article number
Each article SHALL have a visible article number (the BMD article number) stored as text. Surrounding whitespace SHALL be removed; leading zeros, letters and case SHALL be kept. The number SHALL be 1 to 30 characters from letters, digits, "-", "." and "/". Uniqueness SHALL be checked case-insensitively within the company; another company MAY use the same number. The technical id stays internal.

#### Scenario: Leading zeros kept
- **WHEN** the company saves article number " 000123 "
- **THEN** the article shows "000123"

#### Scenario: Case-insensitive duplicate
- **WHEN** an article "AB-10" exists and the company saves another article "ab-10" in the same company
- **THEN** the save is rejected with "Diese Artikelnummer ist bereits vergeben."

#### Scenario: Same number in another company
- **WHEN** company B saves article number "000123" while company A has an article "000123"
- **THEN** the article is stored for company B

#### Scenario: Invalid characters
- **WHEN** the company saves article number "12 34"
- **THEN** the save is rejected with "Artikelnummer: nur Buchstaben, Ziffern, Bindestrich, Punkt und Schrägstrich, höchstens 30 Zeichen."

#### Scenario: Number shown in lists
- **WHEN** the company opens article management or a partner opens "Meine Artikel"
- **THEN** each article shows its article number and the list search finds articles by article number

### Requirement: Points and product group per article
Each article SHALL store PP (Provisionspunkte) and QP (Qualifikationspunkte) per piece as separate non-negative decimals with two decimal places, defaulting to 0, and a required product group A, B, C, D or E. PP and QP SHALL be visible and editable only in the company area in this stage.

#### Scenario: Points stored separately
- **WHEN** the company saves an article with PP 12.50 and QP 10.00
- **THEN** the article shows PP 12.50 and QP 10.00 in the company area

#### Scenario: Negative points rejected
- **WHEN** the company saves PP -1
- **THEN** the save is rejected with "PP und QP dürfen nicht negativ sein."

#### Scenario: Invalid product group
- **WHEN** a request contains product group "F"
- **THEN** the save is rejected with "Bitte eine Produktgruppe von A bis E wählen."

#### Scenario: Partner does not see points
- **WHEN** a partner loads its enabled articles
- **THEN** the response and the view contain no PP, QP or product group

### Requirement: Existing articles migrated to the extended master
On migration, every existing article without an article number SHALL receive a generated number made of its technical id padded to six digits with leading zeros, PP 0, QP 0 and product group E. Generated numbers SHALL be replaced by real BMD numbers before real data is used.

#### Scenario: Demo article migrated
- **WHEN** the application starts on a database with article id 42 without article number
- **THEN** the article gets article number "000042", PP 0, QP 0 and product group E
