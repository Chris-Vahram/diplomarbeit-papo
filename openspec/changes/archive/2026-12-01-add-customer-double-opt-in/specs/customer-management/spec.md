## MODIFIED Requirements

### Requirement: Partner can create an end customer from the overview
The partner-only page "Meine Endkunden" SHALL provide an action to create an end customer independently of an order. The form SHALL require a last name, a complete address and an e-mail address, SHALL accept optional first name and telephone number, and SHALL require the four checkboxes defined in `customer-double-opt-in`. A submitted form SHALL create the end customer for the authenticated partner only with status `DOI_OFFEN` and SHALL show the new entry in the overview without requiring a page reload.

#### Scenario: Partner creates an end customer from the overview
- **WHEN** an authenticated partner submits valid end-customer data with all four checkboxes from "Meine Endkunden"
- **THEN** the system creates the end customer for that partner and shows it in the overview with "Noch keine Bestellung" and „Wartet auf Bestätigung“

#### Scenario: Required end-customer data is missing
- **WHEN** a partner submits the creation form without a last name, a complete address or an e-mail address
- **THEN** the form prevents submission and keeps entered valid values visible for correction

#### Scenario: Partner isolation on standalone creation
- **WHEN** a partner creates an end customer from the overview
- **THEN** the end customer is associated with the authenticated partner resolved server-side and is not visible to another partner

#### Scenario: Optional contacts and later reuse
- **WHEN** a partner saves a customer with valid required fields and no first name or phone
- **THEN** creation succeeds without creating an order, and that customer can be selected for a later order once it is confirmed

#### Scenario: Complete address validation
- **WHEN** last name, e-mail, street, house number, postal code, city or country is missing or blank in a direct creation request
- **THEN** the API rejects it with status 400 and no new customer is persisted

#### Scenario: Wrong role or inactive partner
- **WHEN** an unauthenticated user or company user requests the customer list or creation endpoint
- **THEN** access is denied with 401 or 403 respectively
- **AND** an authenticated inactive partner's creation request is denied with 403 without saving a customer

### Requirement: Reusable end-customer records
The system SHALL store end customers (Kunde) as reusable records. A partner SHALL be able to select an existing, confirmed end customer when placing an order. New end customers SHALL be created only through the creation dialog, not as part of an order request.

#### Scenario: Create new customer before ordering
- **WHEN** a partner creates a new end customer with last name, address, e-mail and the required checkboxes
- **THEN** the system stores the customer and makes it selectable for future orders after DOI confirmation

#### Scenario: Reuse existing customer
- **WHEN** a partner selects a previously created, confirmed end customer for a new order
- **THEN** the system links the new order to that existing customer without re-entering data

#### Scenario: Order request with inline customer data
- **WHEN** an order request contains new-customer data instead of an existing customer id
- **THEN** the request is rejected with 400 and no customer or order is saved

### Requirement: Mandatory customer fields
Portal end-customer records SHALL require a last name (Nachname), an address and an e-mail address on creation and on every edit. First name and phone are optional. Shop end customers keep their own checkout validation.

#### Scenario: Missing mandatory field
- **WHEN** a partner tries to save an end customer without last name, address or e-mail
- **THEN** the system rejects the save and shows an understandable validation message

#### Scenario: Legacy customer without e-mail is edited
- **WHEN** a partner edits a legacy customer that has no e-mail address
- **THEN** the save requires an e-mail address and entering it starts the DOI process for that customer

### Requirement: Partner can edit own end customer
A partner SHALL be able to edit the last name, first name, address, e-mail and phone of an end customer they own from the "Meine Endkunden" list, unless the customer is in `DOI_ABGELAUFEN`. The same mandatory-field validation as creation SHALL apply. A changed e-mail address SHALL restart the DOI process as defined in `customer-double-opt-in`. The update SHALL be resolved against the authenticated partner on the server; it SHALL NOT be possible to update another partner's customer. Changes SHALL apply to the customer record itself and are therefore visible in all orders that reference it.

#### Scenario: Partner corrects a customer
- **WHEN** a partner opens "Bearbeiten" for one of their customers, changes the address and saves
- **THEN** the customer is updated, a German success message is shown and the list shows the new address

#### Scenario: Mandatory field removed
- **WHEN** a partner clears the last name, address or e-mail and saves
- **THEN** the update is rejected with a German validation message and the stored customer stays unchanged

#### Scenario: E-mail changed
- **WHEN** a partner changes the e-mail address and saves
- **THEN** the customer is updated, its status becomes `DOI_OFFEN` and a German message says that a new confirmation mail was sent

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

### Requirement: Partner can delete an end customer without orders
The page "Meine Endkunden" SHALL offer a delete action for each own end customer that has no orders. Deleting SHALL require a confirmation naming the customer. The system SHALL delete the customer together with its confirmation links and queued customer mails, SHALL keep the authorization record and SHALL write a deletion log entry with step `MANUAL` containing only ids, the previous DOI status and the time. End customers with orders SHALL NOT be deletable, because orders and commission records keep their customer.

#### Scenario: Partner deletes a customer without orders
- **WHEN** a partner confirms the deletion of an own end customer without orders
- **THEN** the customer, its confirmation links and its customer mails are deleted, a `MANUAL` deletion log entry is written and the customer disappears from the overview

#### Scenario: Customer with orders
- **WHEN** a partner requests the deletion of an own end customer that has orders
- **THEN** the API answers 409 with a German message and nothing is deleted
- **AND** the overview shows no delete action for that customer

#### Scenario: Foreign customer, wrong role
- **WHEN** a partner requests the deletion of another partner's customer
- **THEN** the API answers 404 and nothing is deleted
- **AND** a company user gets 403 and an unauthenticated request 401
