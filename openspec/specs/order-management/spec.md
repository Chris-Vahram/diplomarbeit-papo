# order-management Specification

## Purpose
Partner-driven orders for end customers with automatic partner assignment, the status flow submitted -> reviewed -> fulfilled, shipping confirmation, and guards against inactive partners, double submission and unrealistic quantities.
## Requirements
### Requirement: Shipping confirmation on fulfilment
When the company advances an order to `fulfilled`, the system SHALL render a simulated shipping confirmation in-app (no real e-mail send), consistent with the simulated order confirmation shown on submission. This satisfies the shipping-confirmation half of FR-17, which is currently missing.

#### Scenario: Company sets an order to fulfilled
- **WHEN** the company changes an order's status to `fulfilled`
- **THEN** the system shows a simulated shipping-confirmation view for that order (order reference, Kunde, items) marked clearly as simulated / not sent

#### Scenario: No real e-mail is sent
- **WHEN** a shipping confirmation is rendered
- **THEN** no real e-mail is dispatched; the confirmation exists only in-app

### Requirement: Inactive partners cannot receive new orders
The system SHALL prevent creation of new orders for an inactive partner on every order-creation path, including the company manual-order path. An attempt SHALL be rejected with a German validation error and SHALL NOT create an order or a commission record.

#### Scenario: Company creates a manual order for an inactive partner
- **WHEN** the company submits a manual order targeting a partner whose `active` flag is false
- **THEN** the system rejects the request with a German error message and creates no order and no commission record

#### Scenario: Company creates a manual order for an active partner
- **WHEN** the company submits a manual order targeting an active partner
- **THEN** the order is created normally

### Requirement: Existing Endkunde selection is deliberate
The shared order form SHALL require the user to choose an existing Endkunde explicitly and SHALL NOT silently preselect the first customer. The form SHALL NOT offer a new-customer mode; portal Endkunden that are not `DOI_BESTAETIGT` SHALL be shown with their DOI status but SHALL NOT be selectable. This behavior SHALL apply to partner order creation and company manual-order creation.

#### Scenario: Existing-customer mode opens
- **WHEN** an order form opens
- **THEN** the customer field shows a disabled German prompt and no Endkunde id is selected

#### Scenario: Submission without an existing customer
- **WHEN** the user submits without choosing an Endkunde
- **THEN** the browser blocks submission and shows a German validation message asking for an Endkunde

#### Scenario: Explicit customer selection
- **WHEN** the user chooses an existing confirmed Endkunde and submits an otherwise valid order
- **THEN** the selected Endkunde id is included and order creation proceeds normally

#### Scenario: Unconfirmed customer not selectable
- **WHEN** the customer list contains an Endkunde in `DOI_OFFEN` or `DOI_ABGELAUFEN`
- **THEN** that Endkunde is shown with its status and cannot be chosen for the order

### Requirement: Partner order history is newest first
The partner order-list API SHALL return the authenticated partner's orders in descending order so the newest order appears first while partner scoping remains unchanged.

#### Scenario: Partner has multiple orders
- **WHEN** the partner loads `Meine Bestellungen`
- **THEN** orders are returned newest first by descending order id

#### Scenario: Fresh order is visible first
- **WHEN** a partner completes a new order and returns to `Meine Bestellungen`
- **THEN** the new order appears as the first order in the list

#### Scenario: Partner isolation remains unchanged
- **WHEN** a partner loads their ordered history
- **THEN** no order belonging to another partner is returned

### Requirement: Order submission is guarded against duplicate double-click
The system SHALL prevent a duplicate order (and duplicate commission record) from being created when a partner submits an order form multiple times in quick succession, on every order-creation entry point available to the partner.

#### Scenario: Partner double-clicks submit
- **WHEN** a partner clicks the order-submit button twice in quick succession before the first request completes
- **THEN** only one order and one commission record are created

### Requirement: Order item quantity has a sane upper bound
Order item quantity SHALL be rejected with a German validation error if it exceeds a defined maximum, rather than being accepted and risking a numeric-overflow failure when the order total is computed and stored.

#### Scenario: Quantity exceeds the maximum
- **WHEN** an order item's quantity exceeds the defined maximum
- **THEN** the system rejects the request with a German validation error and creates no order

### Requirement: Partner-driven order creation
A partner SHALL be able to create an order for a selected, DOI-confirmed end customer containing one or more enabled articles, each with a quantity.

#### Scenario: Create multi-line order
- **WHEN** a partner selects a confirmed end customer, adds several enabled articles with quantities, and submits
- **THEN** the system stores the order with one order item per article line and computes the order value

#### Scenario: Invalid order submission
- **WHEN** a partner submits an order with no articles or an invalid quantity
- **THEN** the system rejects the submission and shows an understandable validation message

#### Scenario: Unconfirmed end customer
- **WHEN** a partner submits an order for an end customer without DOI confirmation
- **THEN** the system rejects the submission with „Bestellung erst nach Bestätigung durch den Endkunden möglich.“

### Requirement: Automatic order-to-partner assignment
The system SHALL automatically assign each internal order to the partner who created it and each shop order to the partner owning the shop it was placed in.

#### Scenario: Order assigned to creating partner
- **WHEN** a partner submits a valid order
- **THEN** the stored order's assigned partner is that partner, with no manual assignment step

#### Scenario: Shop order assigned to shop owner
- **WHEN** a visitor places an order in shop "huemer-elektro-gmbh"
- **THEN** the order is assigned to the partner owning that shop and a commission record is created as for internal orders

### Requirement: Order storage
The system SHALL store per order at least: order identifier, order date, assigned partner, end customer, a snapshot of the end customer at submission (customer type, company name, salutation, first name, last name, billing address and delivery address), the price zone, ordered articles with quantities (order items with snapshots of gross unit price, net unit price, tax rate, PP, QP and product group of that price zone, the article's commission model, Fachbereich and „Einschulung erforderlich“ at the time of ordering), order status, derived gross order value, derived net order value and derived tax amount. The snapshot delivery address SHALL be the customer's different delivery address if one exists, otherwise a copy of the billing address. „Einschulung erforderlich“ SHALL be stored as yes, no or open exactly as classified on the article; order items created before this change SHALL keep no commission-model, Fachbereich or instruction snapshot.

#### Scenario: Order record completeness
- **WHEN** an order is created
- **THEN** the stored order contains all listed fields and each order item keeps the gross and net unit price, tax rate, PP, QP, product group, commission model, Fachbereich and „Einschulung erforderlich“ at time of order

#### Scenario: Later price change does not alter orders
- **WHEN** the company changes an article's price, tax rate, PP, QP, product group, commission model, Fachbereich or „Einschulung erforderlich“ after an order was placed
- **THEN** the existing order's items, totals and commission remain unchanged

#### Scenario: Unclassified article
- **WHEN** an order contains an article whose „Einschulung erforderlich“ is still open
- **THEN** the order item stores „open“, not „no“

#### Scenario: Legacy order items
- **WHEN** the application starts after this change with existing order items
- **THEN** they keep no commission-model, Fachbereich or instruction snapshot and nothing is derived from today's article data

#### Scenario: Later customer change does not alter orders
- **WHEN** a partner changes the name, company name or an address of an end customer after an order was placed
- **THEN** the existing order's detail view, printed document, mails and CSV export still show the data at submission

#### Scenario: Customer without different delivery address
- **WHEN** an order is created for a customer without delivery address
- **THEN** the order's delivery address equals its billing address

### Requirement: Order visibility
The system SHALL show the company all orders of its own partners and only its own orders to each partner. Orders of another company's partners SHALL be invisible and unchangeable for the company.

#### Scenario: Company sees all orders
- **WHEN** the company opens the order list
- **THEN** orders from all of its own partners are shown with their assigned partner, and no order of another company

#### Scenario: Partner sees only own orders
- **WHEN** a partner opens the order list
- **THEN** only orders assigned to that partner are shown

#### Scenario: Foreign order by id
- **WHEN** a company user changes the status of, marks as seen, or lists mails of an order of another company
- **THEN** the request returns 404 and the order is unchanged

#### Scenario: Manual order for foreign partner
- **WHEN** a company user creates a manual order for a partner of another company
- **THEN** the request returns 404 and no order is created

### Requirement: Order status workflow
The system SHALL support order statuses `submitted`, `reviewed`, and `fulfilled`. Only the company SHALL change status; partners SHALL view it.

#### Scenario: Company advances status
- **WHEN** the company moves an order from submitted to reviewed to fulfilled
- **THEN** the system saves each status change

#### Scenario: Partner cannot change status
- **WHEN** a partner attempts to change an order status
- **THEN** the system rejects the action; the partner can only view status

### Requirement: Order confirmation
After a valid order submission the system SHALL display an on-screen confirmation with an order summary and render a simulated order/shipping confirmation e-mail in-app (no real send).

#### Scenario: On-screen confirmation
- **WHEN** a partner submits a valid order
- **THEN** the system shows an on-screen summary and a simulated confirmation e-mail view

### Requirement: Order origin
Every order SHALL have an origin `INTERNAL` (entered in the portal) or `SHOP` (placed in a partner shop). Existing orders SHALL be migrated to `INTERNAL`. Company and partner order lists and details SHALL show the origin; lists SHALL be filterable by origin. Independent of origin every order SHALL have a purpose `CUSTOMER` or `OWN`; existing orders SHALL be migrated to `CUSTOMER`. Own orders SHALL carry the badge „Eigenbestellung“ in lists, details, confirmation and printed document, and order lists SHALL be filterable by purpose.

#### Scenario: Shop order visible to partner
- **WHEN** a shop order is placed in the partner's shop
- **THEN** it appears in the partner's order list with the badge "Shop" and status submitted

#### Scenario: Own order badge and filter
- **WHEN** the company filters its order list by „Eigenbestellung“
- **THEN** only own orders are listed, each with the badge „Eigenbestellung“

### Requirement: Orders use price zone AT
Every order SHALL store a price zone `AT` or `DE` and SHALL snapshot the article values of that zone. A portal order (partner order or company manual order) SHALL use zone `DE` when the delivery country of the customer is `DE`, otherwise zone `AT`. Shop orders SHALL use zone `AT`. An order in zone `DE` SHALL be rejected with 409 „Für <Artikelname> ist kein Preis für Deutschland hinterlegt.“ when one of its articles has no DE zone; no order is stored in that case.

#### Scenario: Austrian customer
- **WHEN** a partner orders an article that has AT net 10.00 / 20 % and DE net 9.50 / 19 % for a customer with delivery country `AT`
- **THEN** the order has zone `AT` and the order item stores net 10.00, tax rate 20 and gross 12.00

#### Scenario: German delivery address
- **WHEN** a partner orders the same article for a customer with billing country `AT` and delivery country `DE`
- **THEN** the order has zone `DE` and the order item stores net 9.50, tax rate 19 and gross 11.31

#### Scenario: Article without DE zone
- **WHEN** an order for a customer with delivery country `DE` contains an article without DE zone
- **THEN** the request is rejected with 409 naming the article and no order or commission record is stored

#### Scenario: Shop order
- **WHEN** a visitor orders in a partner shop with country "Deutschland"
- **THEN** the order has zone `AT`

### Requirement: Legacy order lines keep their arithmetic
Order items created before net snapshots existed SHALL keep no net, PP, QP or product-group snapshot. Order totals of old and new items SHALL be derived from the gross snapshot in the same way, so the stored totals do not change and an older version reads new orders correctly.

#### Scenario: Legacy order line unchanged
- **WHEN** an order from before this change has 3 pieces at gross 12.99 and 20 percent with stored net value 32.48
- **THEN** after the change its details and receipt still show net 32.48 and its item has no net, PP, QP or product-group snapshot

### Requirement: Portal orders require legal confirmation
Every portal order creation path (partner order and company manual order) SHALL require a complete confirmation according to `order-legal-confirmation` before an order is stored, except own orders (purpose `OWN`, on both paths), for which no confirmation on behalf of a third party is required and no confirmation record is stored; who entered an own order is stored on the order instead (`partner-own-order`). The check SHALL run after the DOI check and SHALL be shared by both paths.

#### Scenario: Company manual order without confirmation
- **WHEN** the company submits a manual order without all three confirmations
- **THEN** the request is rejected with 400 and no order or commission record is created

#### Scenario: Own order without confirmation
- **WHEN** a partner submits an own order without confirmations
- **THEN** the order is created, the wizard showed no confirmation step and no confirmation record exists

### Requirement: Orders store legal text versions
Every new order, portal or shop, SHALL store the versions of the AGB and Widerrufsbelehrung valid for it: for portal orders the confirmed versions, for shop orders the company's current versions at order time. Orders created before this change SHALL keep empty versions.

#### Scenario: Shop order
- **WHEN** a visitor places a shop order
- **THEN** the stored order carries the company's current AGB and Widerrufsbelehrung versions

### Requirement: Ordering requires a valid customer country
A portal order SHALL be rejected with 409 „Bitte zuerst das Land des Endkunden ergänzen.“ when the customer's billing or delivery country is not `AT` or `DE`; this applies to portal and shop customers alike. The order wizard and the company manual order SHALL show such a customer as not orderable with the reason „Land fehlt“.

#### Scenario: Legacy customer with unclear country
- **WHEN** a partner submits an order for a confirmed customer whose country is "Ö"
- **THEN** the request is rejected with 409 and the wizard showed the customer as „Land fehlt“

### Requirement: Existing orders get a snapshot once
On startup the system SHALL fill the snapshot of every order that has none from the current data of its end customer and SHALL set its price zone to `AT`. Orders whose customer has no address any more SHALL keep empty address snapshots and SHALL show „Adresse nicht gespeichert“. The backfill SHALL be idempotent and SHALL NOT change order items, totals or commission records.

#### Scenario: Legacy order
- **WHEN** the application starts with an order from before this change
- **THEN** the order has zone `AT` and a snapshot equal to the customer's current name and address, and its totals are unchanged

#### Scenario: Second start
- **WHEN** the application starts again after a customer was edited
- **THEN** the order's snapshot is not overwritten

### Requirement: Own order mails go to the partner only
For an own order the system SHALL send no customer order confirmation and no shipping confirmation to a customer address; the partner SHALL receive exactly one order mail and one shipping mail marked „Eigenbestellung“, including the discount per line.

#### Scenario: One mail on own order
- **WHEN** a partner places an own order
- **THEN** exactly one order mail is queued, addressed to the partner
