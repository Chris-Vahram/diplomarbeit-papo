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

### Requirement: Customer scoping per partner
Each Kunde record SHALL be owned by the partner who created it. A partner SHALL only see, select and edit Kunde records they themselves created; partners SHALL NOT see, select or edit another partner's customers. The company SHALL see all Kunde records owned by its own partners through the company end-customer overview defined in `company-customer-management`, and through the detail of their orders; it SHALL NOT see Kunde records of another company's partners.

#### Scenario: Partner selects from own customer list only
- **WHEN** a partner opens the "select existing customer" list while creating an order
- **THEN** only Kunde records created by that partner are shown

#### Scenario: Company views a customer via an order
- **WHEN** the company views an order
- **THEN** the linked Kunde's data is visible as part of that order's detail (company sees all orders, and therefore all linked Kunden through them)

#### Scenario: Company views customers without orders
- **WHEN** a partner of the company has an end customer without any order
- **THEN** the company sees this customer in its end-customer overview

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

### Requirement: Customer origin
Every Kunde SHALL have an origin `PORTAL`, `SHOP` or `SELF`. Existing records SHALL be migrated to `PORTAL`. A shop order SHALL always create a new Kunde owned by the shop's partner with origin `SHOP`, including the e-mail address; it SHALL NOT match or modify existing Kunde records. Origin `SELF` SHALL be used only for the partner's own customer „Eigenbedarf“ (`partner-own-order`). The partner customer list SHALL show the origin.

#### Scenario: Repeat shop customer
- **WHEN** the same person orders twice in a shop
- **THEN** two Kunde records with origin "Shop" exist and no existing record was changed

#### Scenario: Shop customer stays partner-scoped
- **WHEN** a shop order creates a Kunde
- **THEN** only the shop's partner (and the company via the order) can see it

#### Scenario: Own customer origin
- **WHEN** a partner views „Meine Endkunden“
- **THEN** their own customer is shown with the origin label „Eigenbedarf“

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

### Requirement: Last change of an end customer
Every successful edit of an end customer by the company or by the owning partner SHALL store the time, the role (`COMPANY` or `PARTNER`) and the login subject of the change on the customer. Creation, DOI transitions, reminders and automatic deletion steps SHALL NOT change these values. Customers never edited after this capability SHALL have no last-change values and SHALL be shown as „keine Angabe“. When the last change was made by the company, the partner's edit dialog SHALL show „Zuletzt von der Firma geändert am <Datum>“. The login subject SHALL NOT be shown to the partner.

#### Scenario: Company edit is recorded
- **WHEN** the company edits a customer
- **THEN** time, role `COMPANY` and the company user's login subject are stored on the customer

#### Scenario: Partner sees company change
- **WHEN** the partner opens „Bearbeiten“ for a customer last changed by the company
- **THEN** the dialog shows „Zuletzt von der Firma geändert am“ with the date

#### Scenario: Partner edit overwrites the marker
- **WHEN** the partner edits that customer afterwards
- **THEN** the stored role becomes `PARTNER` and the company hint is no longer shown

#### Scenario: DOI confirmation does not count as change
- **WHEN** a customer confirms its DOI link
- **THEN** the last-change values stay unchanged

### Requirement: Own customer pinned and protected
In „Meine Endkunden“ the own customer SHALL always be listed first, independent of sorting, filters for dormancy and search, labelled „Eigenbedarf“ and offering „Für mich bestellen“. Partners SHALL NOT edit or delete it; edit and delete actions SHALL be hidden and the server SHALL reject them with 409 „Eigenbedarf wird aus Ihren Stammdaten übernommen.“ The dormancy marker SHALL NOT apply to it. Missing master data SHALL show „Stammdaten ergänzen“ with a link to the partner's own data.

#### Scenario: Pinned on top
- **WHEN** the partner sorts „Meine Endkunden“ by name descending
- **THEN** „Eigenbedarf“ remains the first row

#### Scenario: Edit rejected
- **WHEN** a partner sends an update or delete for their own customer
- **THEN** the request is rejected with 409 and the record is unchanged
