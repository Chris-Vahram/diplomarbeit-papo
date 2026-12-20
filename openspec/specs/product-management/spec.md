# product-management Specification

## Purpose
Central company management of articles: content, price, category, availability, image and validation, with list search and pagination.
## Requirements
### Requirement: Product list search, filter, and pagination
The company product list SHALL support searching by name, filtering by availability, and pagination, to remain usable at the client's catalog scale (~800 articles).

#### Scenario: Company searches products by name
- **WHEN** the company enters a search term in the product list
- **THEN** the system shows only products whose name matches the search term

#### Scenario: Company pages through products
- **WHEN** the product list has more entries than fit on one page
- **THEN** the system shows a page of results and lets the company navigate to further pages

### Requirement: Product image in the company product list
The company product list SHALL display a product image thumbnail per row, so articles are visually recognisable at catalogue scale.

#### Scenario: Product with an image
- **WHEN** a product has an image URL and the company opens the product list
- **THEN** the system shows the product's image as a thumbnail in that product's row

#### Scenario: Product without an image
- **WHEN** a product has no image URL
- **THEN** the system shows a neutral placeholder in place of the thumbnail, not a broken-image indicator

### Requirement: Company sets a product image via upload, gallery, or URL
The company product form SHALL let the company set a product's image by uploading a new file, by picking a previously-uploaded image from the gallery, or by entering an external image URL, and SHALL show a preview of the current selection.

#### Scenario: Set image by upload
- **WHEN** the company uploads an image while creating or editing a product
- **THEN** the product uses that uploaded image and the form shows a preview of it

#### Scenario: Set image from the gallery
- **WHEN** the company picks a previously-uploaded image from the gallery
- **THEN** the product uses that image and the form shows a preview of it

#### Scenario: Set image by external URL
- **WHEN** the company enters an external image URL
- **THEN** the product uses that URL and the form shows a preview of it

#### Scenario: No image
- **WHEN** the company leaves the image unset (no upload, no gallery pick, no URL)
- **THEN** the product has no image and its list row shows the neutral placeholder

#### Scenario: Selected image appears in the product lists
- **WHEN** a product's image is set by upload or gallery pick
- **THEN** the company product list and the partner enabled-products list show that image as the row thumbnail

### Requirement: Controlled article category assignment
Company article creation and editing SHALL support one optional category identifier. Article responses SHALL retain the category display name and add its identifier. Legacy category-name writes SHALL resolve only known categories; simultaneous nonnull category name and identifier SHALL be rejected with 400. Omitting or clearing both SHALL remove the optional assignment under the existing full-update contract.

#### Scenario: Category selected by identifier
- **WHEN** the company saves an article with a known active category identifier
- **THEN** the article response contains that identifier and the current category name

#### Scenario: Legacy name compatibility
- **WHEN** a legacy client submits only a known category name
- **THEN** the same controlled assignment rules apply without creating a category

#### Scenario: Conflicting or unknown input
- **WHEN** both category inputs are nonnull or the selected category is unknown
- **THEN** the API rejects the request with 400 and no article change

#### Scenario: Category removed
- **WHEN** the company submits an article without a category
- **THEN** the article remains valid and its category fields are null

#### Scenario: Concurrent deactivation
- **WHEN** article assignment races with deactivation of the selected category
- **THEN** assignment either commits while the category is active or is rejected after deactivation, never bypassing the active-state rule

### Requirement: Company manages products
The company SHALL be able to create, view, edit, and manage products/articles centrally. Each article SHALL store at least article number, name, AT net price with tax rate, PP, QP, product group, description and availability status, and optionally a DE net price with tax rate, article category, Fachbereich and image reference.

#### Scenario: Create product
- **WHEN** the company submits an article with article number, name, AT net price, tax rate, PP, QP, product group, description and availability
- **THEN** the system stores the article and shows a success confirmation

#### Scenario: Edit product price
- **WHEN** the company changes an article's net price or tax rate
- **THEN** the system saves the new values as the single central price used everywhere; existing orders keep their snapshots

### Requirement: Central product content control
Product price and description SHALL be controlled solely by the company. Partners SHALL NOT modify central product master data.

#### Scenario: Partner cannot edit product
- **WHEN** a partner attempts to modify a product's price or description
- **THEN** the system rejects the action (unauthorized / not editable)

### Requirement: Product availability
A product marked unavailable SHALL NOT be orderable, even if it is enabled for a partner.

#### Scenario: Order attempt on unavailable product
- **WHEN** a partner attempts to add an unavailable product to a new order
- **THEN** the system prevents adding it and shows a clear message

### Requirement: Product validation
The system SHALL validate required article fields before saving and SHALL reject an article number that already exists for another article of the same company, with an understandable German message.

#### Scenario: Missing required product field
- **WHEN** the company saves an article with a required field empty
- **THEN** the system rejects the save and shows an understandable validation message

#### Scenario: Duplicate article number
- **WHEN** the company saves an article with article number "000123" while another article of the same company has "000123"
- **THEN** the system rejects the save with "Diese Artikelnummer ist bereits vergeben."

### Requirement: Visible article number
Each article SHALL have a visible article number (the BMD article number) stored as text. Surrounding whitespace SHALL be removed; leading zeros, letters and case SHALL be kept. The number SHALL be 1 to 30 characters from letters, digits, "-", "." and "/". Uniqueness SHALL be checked case-insensitively and locale-independently within the company; another company MAY use the same number. The technical id stays internal.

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
Each article SHALL store PP (Provisionspunkte) and QP (Qualifikationspunkte) per piece as separate non-negative decimals with two decimal places, defaulting to 0, a required product group A, B, C, D or E, and an optional commission model. The company SHALL edit these values. A partner SHALL see PP and QP of its enabled articles; product group and commission model SHALL stay in the company area. The public shop catalogue SHALL show none of these values.

#### Scenario: Points stored separately
- **WHEN** the company saves an article with PP 12.50 and QP 10.00
- **THEN** the article shows PP 12.50 and QP 10.00 in the company area

#### Scenario: Negative points rejected
- **WHEN** the company saves PP -1
- **THEN** the save is rejected with "PP und QP dürfen nicht negativ sein."

#### Scenario: Invalid product group
- **WHEN** a request contains product group "F"
- **THEN** the save is rejected with "Bitte eine Produktgruppe von A bis E wählen."

#### Scenario: Partner sees points
- **WHEN** a partner loads its enabled articles
- **THEN** each article shows PP and QP, but no product group and no commission model

#### Scenario: Shop shows no points
- **WHEN** a visitor loads the public shop catalogue
- **THEN** the response and the view contain no PP, QP, product group or commission model

### Requirement: Existing articles migrated to the extended master
On migration, every existing article without an article number SHALL receive the placeholder number "PAPO-" followed by its full technical id, PP 0, QP 0 and product group E. The article list SHALL mark placeholder numbers as "vorläufig". Placeholder numbers SHALL be replaced by real BMD numbers before real data is used.

#### Scenario: Demo article migrated
- **WHEN** the application starts on a database with article id 42 without article number
- **THEN** the article gets article number "PAPO-42", PP 0, QP 0 and product group E

#### Scenario: Large id not truncated
- **WHEN** an article with id 1000000 is migrated
- **THEN** its number is "PAPO-1000000"

### Requirement: Reserved prefix and concurrent saves
The prefix "PAPO-" SHALL be reserved for generated placeholder numbers and rejected in manual entry and import. Saving article numbers SHALL be serialized per company so that concurrent saves cannot both take the same number.

#### Scenario: Reserved prefix
- **WHEN** the company saves article number "PAPO-7"
- **THEN** the save is rejected with "Das Präfix PAPO- ist für vorläufige Nummern reserviert."

#### Scenario: Concurrent saves with the same number
- **WHEN** two company users save different articles with the number "1001" at the same time
- **THEN** exactly one save succeeds and the other is rejected with "Diese Artikelnummer ist bereits vergeben."
