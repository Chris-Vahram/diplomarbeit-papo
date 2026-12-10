# customer-management Specification

## Purpose
Partner-scoped end customers: overview with last order date and dormancy marker, creation from the overview with safe submission and clear feedback.

## Requirements

### Requirement: Last order date per end customer
The partner's end-customer list (`GET /api/partner/customers`) SHALL include, per Endkunde, the date of that Endkunde's most recent order as a nullable `lastOrderDate`. An Endkunde with no orders SHALL have `lastOrderDate = null`. The value SHALL be produced by a single bounded, partner-scoped query with no per-Endkunde lookups (no N+1), and the endpoint SHALL continue to resolve the calling partner server-side (`CurrentPartner.resolve()`), never from a client-supplied partner id. (The specific query shape is a design/implementation detail — see design.md.)

#### Scenario: Endkunde with orders
- **WHEN** a partner requests their end-customer list and an Endkunde has one or more orders
- **THEN** that Endkunde's entry carries the date of the most recent of those orders as `lastOrderDate`

#### Scenario: Endkunde without any order
- **WHEN** a partner requests their end-customer list and an Endkunde has never been ordered for
- **THEN** that Endkunde is still included in the response with `lastOrderDate = null`

#### Scenario: Scoping unchanged
- **WHEN** a partner requests their end-customer list
- **THEN** only Endkunden created by that partner are returned, and the last-order dates reflect only that partner's data

### Requirement: Partner end-customer overview page
The portal SHALL provide a partner-only page "Meine Endkunden" (route `#/partner/customers`, sidebar entry "Meine Endkunden") listing the partner's own Endkunden with name, address, and a "Letzte Bestellung" column. The date SHALL be shown in German format (`dd.MM.yyyy`); an Endkunde without orders SHALL show "Noch keine Bestellung" instead of a date. The list SHALL default to oldest-first ordering (Endkunden without any order first, then oldest to newest last order), so dormant Endkunden surface at the top. Endkunden-name text SHALL be HTML-escaped on output.

#### Scenario: Page shows last order dates
- **WHEN** a partner opens "Meine Endkunden"
- **THEN** each own Endkunde appears with its last order date formatted as `dd.MM.yyyy`, and Endkunden without orders show "Noch keine Bestellung"

#### Scenario: Dormant Endkunden surface first
- **WHEN** the partner opens "Meine Endkunden"
- **THEN** Endkunden without any order appear first, followed by the remaining Endkunden from oldest to newest last order

#### Scenario: Umlaut names render correctly
- **WHEN** an Endkunde is named with German special characters (e.g. "Größbacher", "Müller-Lüdenscheidt")
- **THEN** the name renders with correct umlauts/ß in the table, in search results, and in the filtered dormant view, with no broken characters and no HTML injection

#### Scenario: Deep-link protection
- **WHEN** an unauthenticated user or a company user navigates to `#/partner/customers` directly
- **THEN** the router redirects them away, consistent with the existing role-based route protection

### Requirement: Dormant end-customer filter and marker
The "Meine Endkunden" page SHALL let the partner filter to Endkunden without a recent order: an Endkunde counts as dormant when its last order is strictly older than a fixed client-side threshold (default 60 days) or when it has no orders at all. Dormancy SHALL be computed on whole calendar days (date-only), not elapsed milliseconds, so boundary dates are not misclassified by timezone/DST. Dormant rows of Endkunden with at least one order SHALL additionally carry a subtle visual marker (badge "Inaktiv" and row highlight) that uses the same threshold and computation as the filter. Endkunden without any order SHALL show only "Noch keine Bestellung" and no marker.

#### Scenario: Filter shows dormant Endkunden
- **WHEN** the partner activates the dormant filter ("Länger keine Bestellung")
- **THEN** only Endkunden whose last order is older than the threshold, plus Endkunden with no orders at all, remain visible

#### Scenario: Dormant marker matches the filter
- **WHEN** an Endkunde with at least one order is dormant per the threshold
- **THEN** its row shows the "Inaktiv" badge and the dormant row highlight, and it appears in the dormant filter result; a non-dormant Endkunde shows neither

#### Scenario: No marker without orders
- **WHEN** an Endkunde has no orders yet
- **THEN** its "Letzte Bestellung" cell shows only "Noch keine Bestellung" without the "Inaktiv" badge, and it still appears in the dormant filter result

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
- **WHEN** last name, e-mail, „Straße und Hausnummer“, postal code, city or country is missing or blank in a direct creation request
- **THEN** the API rejects it with status 400 and no new customer is persisted

#### Scenario: Wrong role or inactive partner
- **WHEN** an unauthenticated user or company user requests the customer list or creation endpoint
- **THEN** access is denied with 401 or 403 respectively
- **AND** an authenticated inactive partner's creation request is denied with 403 without saving a customer

### Requirement: Created customer is immediately visible
After confirmed creation the overview SHALL clear search and activity filters and show page 1 with the created customer first among customers without orders. Other customers SHALL retain their relative oldest-first ordering. Customer text SHALL remain escaped. Repeated names or addresses SHALL remain permissible, without automatic merging or duplicate rejection.

#### Scenario: Search and pagination would hide the customer
- **WHEN** creation succeeds while search or an activity filter is active and more than 20 customers have no orders
- **THEN** the new customer appears on page 1 with “Noch keine Bestellung” after filters are cleared

#### Scenario: Untrusted text remains text
- **WHEN** a customer name or address contains umlauts or HTML-like text
- **THEN** the overview and subsequent order selection display text without executing markup

### Requirement: Safe customer form submission and cancellation
The creation dialog SHALL be keyboard accessible, have an accessible name, place initial focus in the last-name field and return focus to its opener when closed. Before submission cancellation SHALL create nothing. While a creation request is pending the form SHALL prevent further submissions and dismissal. Rejected submissions SHALL preserve entered values and provide German feedback.

#### Scenario: Repeated submission while pending
- **WHEN** the partner repeats the submit action by click or Enter while the request is pending
- **THEN** repeated UI activation starts only one apiFetch creation call and close/cancel/Escape cannot dismiss the pending form
- **AND** the existing single retry after HTTP 401 and token refresh remains unchanged; transport failures do not trigger a new automatic POST

#### Scenario: Existing authentication retry remains bounded
- **WHEN** the first creation request returns HTTP 401 and token refresh succeeds
- **THEN** the existing authenticated retry may issue exactly one replacement POST, and a further failure is reported without another automatic creation attempt

#### Scenario: Cancellation before submission
- **WHEN** the partner closes or cancels the dialog before submitting
- **THEN** no customer is created and the next opening starts with a clean form

#### Scenario: Validation failure
- **WHEN** the API rejects the form
- **THEN** values remain available for correction and controls become usable again

### Requirement: Save outcome and list refresh have distinct feedback
A confirmed save SHALL remain reported as successful even when the following list refresh fails. The overview SHALL provide an explicit GET-only retry that preserves visibility of the created customer. Until that refresh succeeds the overview SHALL prevent starting a second creation. An unknown transport outcome SHALL be reported as uncertain, retain entered values and offer a list check without automatically repeating creation. Older responses SHALL NOT overwrite a newer list or update a page that has been left.

#### Scenario: Save succeeds but refresh fails
- **WHEN** creation succeeds and the following list request fails
- **THEN** the form closes, “Endkunde angelegt. Liste konnte nicht aktualisiert werden.” is displayed with “Liste erneut laden”, and retry fetches the list without creating another customer
- **AND** the successfully refreshed list still shows the originally created customer on page 1

#### Scenario: Retry checks the list only
- **WHEN** the partner selects “Liste erneut laden” after an uncertain save or failed refresh
- **THEN** the retry performs a GET-only list refresh and never repeats the creation POST

#### Scenario: Transport result is unknown
- **WHEN** the creation response is lost and persistence cannot be confirmed
- **THEN** the form retains its values, reports “Speicherstatus unklar. Bitte zuerst die Endkundenliste prüfen.” and offers a list refresh without automatically repeating creation

#### Scenario: Older refresh cannot overwrite newer state
- **WHEN** an earlier list response arrives after a newer list or after the partner leaves the page
- **THEN** the stale response is ignored and cannot overwrite the current list or another page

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

### Requirement: Customer scoping per partner
Each Kunde record SHALL be owned by the partner who created it. A partner SHALL only see, select and edit Kunde records they themselves created; partners SHALL NOT see, select or edit another partner's customers.

#### Scenario: Partner selects from own customer list only
- **WHEN** a partner opens the "select existing customer" list while creating an order
- **THEN** only Kunde records created by that partner are shown

#### Scenario: Company views a customer via an order
- **WHEN** the company views an order
- **THEN** the linked Kunde's data is visible as part of that order's detail (company sees all orders, and therefore all linked Kunden through them)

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

### Requirement: Customer origin
Every Kunde SHALL have an origin `PORTAL` or `SHOP`. Existing records SHALL be migrated to `PORTAL`. A shop order SHALL always create a new Kunde owned by the shop's partner with origin `SHOP`, including the e-mail address; it SHALL NOT match or modify existing Kunde records. The partner customer list SHALL show the origin.

#### Scenario: Repeat shop customer
- **WHEN** the same person orders twice in a shop
- **THEN** two Kunde records with origin "Shop" exist and no existing record was changed

#### Scenario: Shop customer stays partner-scoped
- **WHEN** a shop order creates a Kunde
- **THEN** only the shop's partner (and the company via the order) can see it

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
