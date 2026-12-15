## MODIFIED Requirements

### Requirement: Partner can edit own end customer
A partner SHALL be able to edit all master data of an end customer they own (customer type, company name, salutation, first and last name, e-mail, telephone, billing address, different delivery address, language) from the "Meine Endkunden" list, unless the customer is in `DOI_ABGELAUFEN`. The creation date SHALL NOT be editable. The same mandatory-field validation as creation SHALL apply. A changed e-mail address SHALL restart the DOI process as defined in `customer-double-opt-in`. The update SHALL be resolved against the authenticated partner on the server; it SHALL NOT be possible to update another partner's customer. Changes SHALL apply to the customer record and to future orders only; existing orders keep the customer data stored at submission.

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
- **THEN** the stored delivery address is removed and future orders use the billing address for delivery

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

#### Scenario: Existing order keeps submitted data
- **WHEN** a customer with existing orders is edited
- **THEN** those orders, including their detail view and printed document, still show the customer data at submission

#### Scenario: Double submission
- **WHEN** the partner clicks save repeatedly while the update is pending
- **THEN** only one update request is sent

### Requirement: Different delivery address
The customer form SHALL offer the checkbox „Lieferadresse weicht ab“. When ticked, a delivery address with the same fields and validation as the billing address SHALL be required; when unticked, no delivery address SHALL be stored. Before submission (confirmation block of the wizard and of the company manual order) the delivery address SHALL be the customer's delivery address if one exists, otherwise the billing address; after submission every view, document, mail and export of the order SHALL use the order's snapshot. The billing address SHALL be labelled „Rechnungsadresse“ and the delivery address „Lieferadresse“, or both together „Rechnungs- und Lieferadresse“ when they are the same.

#### Scenario: Customer with different delivery address
- **WHEN** a partner saves a customer with billing address in Linz and a delivery address in Wels
- **THEN** the order confirmation step shows „Rechnungsadresse“ Linz and „Lieferadresse“ Wels, and the customer order mail names Wels as „Lieferadresse“

#### Scenario: Customer without different delivery address
- **WHEN** a customer has no delivery address
- **THEN** the order confirmation step shows one block „Rechnungs- und Lieferadresse“

#### Scenario: Incomplete delivery address
- **WHEN** „Lieferadresse weicht ab“ is ticked and the delivery postal code is empty
- **THEN** the save is rejected with a German message for the delivery address field

### Requirement: Hint for incomplete legacy master data
A confirmed portal end customer that lacks any data required by `add-customer-master-data` (salutation, first name, telephone, language, a country `AT`/`DE` in the billing address, or the company name for „Firma“) SHALL carry the badge „Angaben ergänzen“ in the overview, whose accessible description lists the missing fields. Missing salutation, first name, telephone, language or company name SHALL NOT block ordering; a missing or invalid country SHALL block ordering as defined in `order-management`. The existing blocking state „Daten unvollständig“ for a customer without address SHALL remain unchanged.

#### Scenario: Legacy customer without telephone
- **WHEN** a partner opens „Meine Endkunden“ and a legacy customer with country `AT` has no telephone and no salutation
- **THEN** the row shows „Angaben ergänzen“ naming „Anrede, Telefon“, and the customer can still be selected for an order

#### Scenario: Legacy customer without valid country
- **WHEN** a legacy customer has the country "Ö"
- **THEN** the row shows „Angaben ergänzen“ naming „Land“ and the order wizard shows the customer as „Land fehlt“

#### Scenario: Hint disappears
- **WHEN** the partner completes the missing data and saves
- **THEN** the badge is no longer shown
