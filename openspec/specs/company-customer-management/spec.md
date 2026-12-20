# company-customer-management Specification

## Purpose
TBD - created by archiving change company-endcustomer-overview. Update Purpose after archive.
## Requirements
### Requirement: Company end-customer overview
The company area SHALL provide a page „Endkunden“ at `#/company/customers` that lists all end customers whose owning partner belongs to the company of the authenticated company user, regardless of origin (portal or shop), DOI status or whether the partner is active. Each row SHALL show the display name with the origin marker, the owning partner's display name, the DOI status badge (none for shop customers), the city of the billing address, the creation date and the last order date. The page SHALL offer a text search over display name, company name, first and last name, e-mail and city, and filters for partner, DOI status and origin. The list SHALL be loaded by `GET /api/company/customers`, which SHALL resolve the company only from the verified login and SHALL NOT return end customers of another company.

#### Scenario: Company sees customers of all its partners
- **WHEN** a company user opens „Endkunden“
- **THEN** the end customers of every partner of that company are listed with partner, DOI status, city, creation date and last order date

#### Scenario: Customers of other companies stay hidden
- **WHEN** two companies each have partners with end customers and a user of the first company opens „Endkunden“
- **THEN** only end customers of the first company's partners are listed

#### Scenario: Search and filter
- **WHEN** the company user enters part of an e-mail address and selects one partner and the DOI status „offen“
- **THEN** only matching customers of that partner with status `DOI_OFFEN` remain visible

#### Scenario: Shop customer listed
- **WHEN** a partner's shop has a registered shop customer
- **THEN** the overview lists it with the shop origin marker and without DOI badge

#### Scenario: Inactive partner
- **WHEN** a partner is deactivated
- **THEN** its end customers remain in the overview and the partner is marked as inactive

#### Scenario: Expired customer with remaining data
- **WHEN** a customer is in `DOI_ABGELAUFEN` and only name and e-mail are stored
- **THEN** the overview lists it with status „abgelaufen“ and an empty city

#### Scenario: Wrong role
- **WHEN** a partner user or an unauthenticated user calls `GET /api/company/customers` or opens `#/company/customers`
- **THEN** the API responds with 403 or 401 and the page is not shown

### Requirement: Company end-customer detail
Selecting an end customer in the company overview SHALL show its detail: customer type, company name, salutation, first and last name, e-mail, telephone, language, billing address, delivery address (or „wie Rechnungsadresse“), origin, creation date, the owning partner with partner number and active state, the DOI data (status, current deadline, confirmation time, legacy marker, reminder sent at), the authorization record of the creation (time and text versions, or „keine Ermächtigung erfasst“ for legacy and shop customers), the customer's orders (date, order id, status, gross total) and the last change (time and whether by company or partner, or „keine Angabe“). The detail SHALL be loaded by `GET /api/company/customers/{id}`; an id of another company or an unknown id SHALL return 404 „Kunde nicht gefunden.“

#### Scenario: Detail of a confirmed customer with orders
- **WHEN** the company user opens a confirmed portal customer that has two orders
- **THEN** master data, addresses, partner, DOI confirmation time, authorization record and both orders are shown

#### Scenario: Legacy customer
- **WHEN** the company user opens a customer marked „Bestand vor DOI“
- **THEN** the detail shows the legacy marker and „keine Ermächtigung erfasst“

#### Scenario: Foreign customer id
- **WHEN** a company user requests the detail of a customer belonging to another company's partner
- **THEN** the API responds with 404 „Kunde nicht gefunden.“ and returns no customer data

### Requirement: Company edits portal end customers
The company SHALL be able to edit the master data of a portal end customer of its own partners (customer type, company name, salutation, first and last name, e-mail, telephone, billing address, delivery address, language) through `PUT /api/company/customers/{id}` and the „Bearbeiten“ action of the overview and detail. The same mandatory-field validation as for partner edits SHALL apply. The creation date, origin, DOI data and owning partner SHALL NOT be editable. A changed e-mail address SHALL restart the DOI process as defined in `customer-double-opt-in`. Customers in `DOI_ABGELAUFEN` SHALL NOT be editable (409). Shop end customers SHALL be read-only for the company (no edit action, API 409 „Shop-Endkunden pflegen ihre Daten selbst.“). Changes SHALL apply to the customer record and to future orders only; existing orders keep the data stored at submission. The edit dialog SHALL NOT show the creation consent checkboxes.

#### Scenario: Company corrects an address
- **WHEN** the company user edits the billing address of a confirmed portal customer and saves
- **THEN** the customer is updated, a German success message is shown, the DOI status stays `DOI_BESTAETIGT` and the overview shows the new city

#### Scenario: Company changes e-mail
- **WHEN** the company user changes the e-mail of a confirmed portal customer and saves
- **THEN** the customer becomes `DOI_OFFEN`, a new DOI mail and the partner notice are queued and a German message says that a new confirmation mail was sent

#### Scenario: Mandatory field removed
- **WHEN** the company user clears the telephone number and saves
- **THEN** the update is rejected with the German validation message and the customer stays unchanged

#### Scenario: Re-entering data after reminder
- **WHEN** a customer confirmed its DOI through the reminder and its address is missing
- **THEN** the company user can enter the address and the customer becomes orderable again

#### Scenario: Expired customer
- **WHEN** the company user views a customer in `DOI_ABGELAUFEN`
- **THEN** no edit action is offered and an API update is rejected with 409

#### Scenario: Shop customer
- **WHEN** the company user views a shop customer
- **THEN** no edit action is offered and an API update is rejected with 409 „Shop-Endkunden pflegen ihre Daten selbst.“

#### Scenario: Foreign customer
- **WHEN** a company user sends an update for a customer of another company's partner
- **THEN** the API responds with 404 „Kunde nicht gefunden.“ and nothing is changed

#### Scenario: Partner role
- **WHEN** a partner user calls `PUT /api/company/customers/{id}`
- **THEN** the request is rejected with 403

#### Scenario: Existing orders unchanged
- **WHEN** the company edits a customer with existing orders
- **THEN** those orders still show the customer data stored at submission

### Requirement: Company cannot reassign or delete end customers
The company area SHALL NOT offer reassigning an end customer to another partner and SHALL NOT offer deleting an end customer. The owning partner SHALL be shown read-only.

#### Scenario: No reassignment
- **WHEN** the company user opens the edit dialog of an end customer
- **THEN** the owning partner is shown but cannot be changed, and an update request containing another partner leaves the owner unchanged

#### Scenario: No delete action
- **WHEN** the company user views the overview or detail
- **THEN** no delete action is offered and no company delete endpoint exists

### Requirement: Company sees own customers marked
The company end-customer overview and detail SHALL show own customers (origin `SELF`) with the label „Eigenbedarf“ and the owning partner, and SHALL offer a filter to hide them. The company SHALL NOT edit or delete an own customer; changes are made in the partner master data. The server SHALL reject such edits with 409 „Eigenbedarf wird aus den Partnerdaten übernommen.“

#### Scenario: Own customer in company list
- **WHEN** the company opens the end-customer overview
- **THEN** each partner's own customer is listed with „Eigenbedarf“ and has no edit action

#### Scenario: Company edit rejected
- **WHEN** a company user sends an update for an own customer
- **THEN** the request is rejected with 409 and the record is unchanged
