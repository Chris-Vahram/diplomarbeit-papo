## MODIFIED Requirements

### Requirement: Partner can create an end customer from the overview
The partner-only page "Meine Endkunden" SHALL provide an action to create an end customer independently of an order. The form SHALL require the customer type, for type „Firma“ the company name, salutation, first name, last name, e-mail address, telephone number, a complete billing address with country, and the language, SHALL offer an optional different delivery address, and SHALL require the four checkboxes defined in `customer-double-opt-in`. A submitted form SHALL create the end customer for the authenticated partner only with status `DOI_OFFEN` and its creation date, and SHALL show the new entry in the overview without requiring a page reload.

#### Scenario: Partner creates an end customer from the overview
- **WHEN** an authenticated partner submits valid end-customer data with all four checkboxes from "Meine Endkunden"
- **THEN** the system creates the end customer for that partner and shows it in the overview with "Noch keine Bestellung" and „Wartet auf Bestätigung“

#### Scenario: Required end-customer data is missing
- **WHEN** a partner submits the creation form without one of the required fields
- **THEN** the form prevents submission and keeps entered valid values visible for correction

#### Scenario: Partner isolation on standalone creation
- **WHEN** a partner creates an end customer from the overview
- **THEN** the end customer is associated with the authenticated partner resolved server-side and is not visible to another partner

#### Scenario: Customer is reusable later
- **WHEN** a partner saves a customer with all required fields and without a different delivery address
- **THEN** creation succeeds without creating an order, and that customer can be selected for a later order once it is confirmed

#### Scenario: Complete data validation
- **WHEN** customer type, salutation, first name, last name, e-mail, telephone, language, „Straße und Hausnummer“, postal code, city or country is missing or blank in a direct creation request, or the type is „Firma“ without company name
- **THEN** the API rejects it with status 400 and a German message naming the field, and no new customer is persisted

#### Scenario: Wrong role or inactive partner
- **WHEN** an unauthenticated user or company user requests the customer list or creation endpoint
- **THEN** access is denied with 401 or 403 respectively
- **AND** an authenticated inactive partner's creation request is denied with 403 without saving a customer

### Requirement: Mandatory customer fields
Portal end-customer records SHALL require customer type, salutation (Herr, Frau or Divers), first name, last name, e-mail address, telephone number, billing address with country, and language on creation and on every edit; for customer type „Firma“ the company name SHALL also be required. The telephone number SHALL contain only digits, spaces and the characters `+ / - ( )`, SHALL contain at least six digits and SHALL be at most 30 characters long; no further format is enforced. Shop end customers keep their own checkout validation.

#### Scenario: Missing mandatory field
- **WHEN** a partner tries to save an end customer without one of the mandatory fields
- **THEN** the system rejects the save and shows an understandable German validation message

#### Scenario: Invalid telephone number
- **WHEN** a partner saves an end customer with telephone "abc" or "12-34"
- **THEN** the save is rejected with „Telefonnummer ist ungültig.“

#### Scenario: Unknown salutation
- **WHEN** a direct request contains a salutation other than Herr, Frau or Divers
- **THEN** the request is rejected with 400 „Bitte eine gültige Anrede wählen.“

#### Scenario: Legacy customer without e-mail is edited
- **WHEN** a partner edits a legacy customer that has no e-mail address
- **THEN** the save requires an e-mail address and entering it starts the DOI process for that customer

#### Scenario: Legacy customer is edited
- **WHEN** a partner edits a customer created before this change that has no salutation, first name, telephone, language or valid country
- **THEN** the save requires the missing values like a new customer

#### Scenario: Shop checkout unchanged
- **WHEN** an end customer orders in a partner shop without salutation, telephone or language
- **THEN** the shop customer is created as before with customer type „Privat“

### Requirement: Partner can edit own end customer
A partner SHALL be able to edit all master data of an end customer they own (customer type, company name, salutation, first and last name, e-mail, telephone, billing address, different delivery address, language) from the "Meine Endkunden" list, unless the customer is in `DOI_ABGELAUFEN`. The creation date SHALL NOT be editable. The same mandatory-field validation as creation SHALL apply. A changed e-mail address SHALL restart the DOI process as defined in `customer-double-opt-in`. The update SHALL be resolved against the authenticated partner on the server; it SHALL NOT be possible to update another partner's customer. Changes SHALL apply to the customer record itself and are therefore visible in all orders that reference it.

#### Scenario: Partner corrects a customer
- **WHEN** a partner opens "Bearbeiten" for one of their customers, changes the address and saves
- **THEN** the customer is updated, a German success message is shown and the list shows the new address

#### Scenario: Mandatory field removed
- **WHEN** a partner clears a mandatory field and saves
- **THEN** the update is rejected with a German validation message and the stored customer stays unchanged

#### Scenario: E-mail changed
- **WHEN** a partner changes the e-mail address and saves
- **THEN** the customer is updated, its status becomes `DOI_OFFEN` and a German message says that a new confirmation mail was sent

#### Scenario: Type changed to private
- **WHEN** a partner changes a customer from „Firma“ to „Privat“ and saves
- **THEN** the company name is removed and the customer is named by first and last name

#### Scenario: Delivery address removed
- **WHEN** a partner unticks „Lieferadresse weicht ab“ and saves
- **THEN** the stored delivery address is removed and orders use the billing address for delivery

#### Scenario: Expired customer
- **WHEN** a partner tries to edit a customer in `DOI_ABGELAUFEN`
- **THEN** the list offers no edit action and an API update is rejected with 409

#### Scenario: Foreign or unknown customer
- **WHEN** a partner sends an update for a customer owned by another partner or for an unknown id
- **THEN** the system responds with 404 „Kunde nicht gefunden.“ and no customer is changed

#### Scenario: Inactive partner
- **WHEN** an inactive partner tries to update a customer
- **THEN** the request is rejected server-side and no customer is changed

#### Scenario: Company role
- **WHEN** a company user calls the partner customer update endpoint
- **THEN** the request is rejected with 403

#### Scenario: Existing order shows corrected data
- **WHEN** a customer with existing orders is edited
- **THEN** those orders, including their detail view and printed document, show the updated customer data

#### Scenario: Double submission
- **WHEN** the partner clicks save repeatedly while the update is pending
- **THEN** only one update request is sent

## ADDED Requirements

### Requirement: Customer type private or company
Every end customer SHALL have a customer type `PRIVAT` („Privat“) or `FIRMA` („Firma“). The creation form SHALL preselect „Privat“ and SHALL show the field „Firmenname“ (required, at most 255 characters) only for „Firma“. For „Firma“ the salutation, first and last name SHALL be labelled as contact person („Kontaktperson“). A customer of type „Privat“ SHALL NOT keep a company name. Shop end customers SHALL be created with type „Privat“.

#### Scenario: Company customer created
- **WHEN** a partner creates a customer with type „Firma“, company name "Muster GmbH" and contact person Frau Anna Huber
- **THEN** the customer is stored with type `FIRMA`, the company name and the contact person

#### Scenario: Company name missing
- **WHEN** a partner saves a customer with type „Firma“ and an empty company name
- **THEN** the save is rejected with „Firmenname ist erforderlich.“

#### Scenario: Company name sent for a private customer
- **WHEN** a direct request has type `PRIVAT` and a company name
- **THEN** the customer is saved without company name

### Requirement: Customer country and language
The country of every portal end-customer address SHALL be chosen from a selection with exactly „Österreich“ (`AT`) and „Deutschland“ (`DE`) and SHALL be stored and exchanged as the ISO code. The API SHALL reject other country values for portal customers with 400 „Bitte Österreich oder Deutschland wählen.“ Every view SHALL display `AT` as „Österreich“ and `DE` as „Deutschland“ and any other stored value unchanged. Every portal end customer SHALL have a language `DE` („Deutsch“, preselected) or `EN` („Englisch“). The language SHALL only be stored and shown; it SHALL NOT change the language of mails or pages.

#### Scenario: Country selected
- **WHEN** a partner selects „Deutschland“ for the billing address and saves
- **THEN** the customer is stored with country `DE` and the overview shows „Deutschland“

#### Scenario: Country outside the selection
- **WHEN** a direct request sends the country "CH" or "Österreich" for a portal customer
- **THEN** the request is rejected with 400 „Bitte Österreich oder Deutschland wählen.“

#### Scenario: Language stored
- **WHEN** a partner selects „Englisch“ and saves
- **THEN** the customer shows language „Englisch“ and its DOI and order mails stay in German

### Requirement: Different delivery address
The customer form SHALL offer the checkbox „Lieferadresse weicht ab“. When ticked, a delivery address with the same fields and validation as the billing address SHALL be required; when unticked, no delivery address SHALL be stored. Wherever an order shows or sends the delivery address (confirmation block before submission, order detail views, printed document, order mails) it SHALL use the customer's delivery address if one exists, otherwise the billing address, and SHALL label the billing address „Rechnungsadresse“ and the delivery address „Lieferadresse“, or both together „Rechnungs- und Lieferadresse“ when they are the same.

#### Scenario: Customer with different delivery address
- **WHEN** a partner saves a customer with billing address in Linz and a delivery address in Wels
- **THEN** the order confirmation step shows „Rechnungsadresse“ Linz and „Lieferadresse“ Wels, and the customer order mail names Wels as „Lieferadresse“

#### Scenario: Customer without different delivery address
- **WHEN** a customer has no delivery address
- **THEN** the order confirmation step shows one block „Rechnungs- und Lieferadresse“

#### Scenario: Incomplete delivery address
- **WHEN** „Lieferadresse weicht ab“ is ticked and the delivery postal code is empty
- **THEN** the save is rejected with a German message for the delivery address field

### Requirement: Customer creation date
The system SHALL store the creation time of every end customer created after this change. Customers created before this change SHALL have no creation date. The edit dialog SHALL show „Angelegt am“ with the date in `dd.MM.yyyy` format, or „vor Einführung erfasst“ when no creation date exists.

#### Scenario: New customer
- **WHEN** a partner creates a customer on 16.12.2026 and opens „Bearbeiten“
- **THEN** the dialog shows „Angelegt am 16.12.2026“

#### Scenario: Legacy customer
- **WHEN** a partner opens „Bearbeiten“ for a customer created before this change
- **THEN** the dialog shows „Angelegt am: vor Einführung erfasst“

### Requirement: Customer display name
Every place that names an end customer (customer overview and search, order wizard selection, order lists and details, dashboard, printed document, mails, CSV export, shop order views) SHALL use one display name: the company name for „Firma“, otherwise first and last name separated by a space and with blanks skipped. Address blocks of a company customer SHALL show the company name followed by „z. Hd. <Anrede> <Vorname> <Nachname>“. The greeting of customer mails SHALL name the person (first and last name, for „Firma“ the contact person) without salutation. The customer overview search SHALL match company name, first name and last name.

#### Scenario: Company customer in lists
- **WHEN** a partner views „Meine Endkunden“ and the order list containing customer "Muster GmbH" with contact Frau Anna Huber
- **THEN** both show "Muster GmbH", and searching for "Huber" finds the customer

#### Scenario: Company customer address block
- **WHEN** an order for "Muster GmbH" is printed
- **THEN** the address block reads "Muster GmbH", "z. Hd. Frau Anna Huber", street, postal code and city, „Österreich“

#### Scenario: Mail greeting
- **WHEN** the order confirmation mail for "Muster GmbH" is sent
- **THEN** it starts with „Guten Tag Anna Huber,“

### Requirement: Hint for incomplete legacy master data
A confirmed portal end customer that lacks any data required by this change (salutation, first name, telephone, language, a country `AT`/`DE` in the billing address, or the company name for „Firma“) SHALL carry the badge „Angaben ergänzen“ in the overview, whose accessible description lists the missing fields. The hint SHALL NOT block ordering. The existing blocking state „Daten unvollständig“ for a customer without address SHALL remain unchanged.

#### Scenario: Legacy customer without telephone
- **WHEN** a partner opens „Meine Endkunden“ and a legacy customer has no telephone and no salutation
- **THEN** the row shows „Angaben ergänzen“ naming „Anrede, Telefon“, and the customer can still be selected for an order

#### Scenario: Hint disappears
- **WHEN** the partner completes the missing data and saves
- **THEN** the badge is no longer shown

### Requirement: Migration of existing customer master data
On every startup the system SHALL set the customer type of customers without type to `PRIVAT` and SHALL replace, in addresses of portal customers, the country values „Österreich“, „Oesterreich“, „Austria“ and `AT` by `AT` and „Deutschland“, „Germany“ and `DE` by `DE` (case-insensitive, trimmed). Other country values SHALL stay unchanged. Shop customers SHALL NOT be changed. The migration SHALL be idempotent and SHALL NOT invent salutation, telephone, language or creation date.

#### Scenario: Austrian legacy customer
- **WHEN** the application starts with a portal customer whose country is " österreich"
- **THEN** the country is `AT`, the type is `PRIVAT` and salutation, telephone and language stay empty

#### Scenario: Unclear country
- **WHEN** the application starts with a portal customer whose country is "Ö"
- **THEN** the country stays "Ö", the customer shows „Angaben ergänzen“ and the edit form shows no preselected country

#### Scenario: Second start
- **WHEN** the application starts again
- **THEN** no further row is changed
