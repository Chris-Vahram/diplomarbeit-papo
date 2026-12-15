## MODIFIED Requirements

### Requirement: Order storage
The system SHALL store per order at least: order identifier, order date, assigned partner, end customer, a snapshot of the end customer at submission (customer type, company name, salutation, first name, last name, billing address and delivery address), the price zone, ordered articles with quantities (order items with snapshots of gross unit price, net unit price, tax rate, PP, QP and product group of that price zone at the time of ordering), order status, derived gross order value, derived net order value and derived tax amount. The snapshot delivery address SHALL be the customer's different delivery address if one exists, otherwise a copy of the billing address.

#### Scenario: Order record completeness
- **WHEN** an order is created
- **THEN** the stored order contains all listed fields and each order item keeps the gross and net unit price, tax rate, PP, QP and product group at time of order

#### Scenario: Later price change does not alter orders
- **WHEN** the company changes an article's price, tax rate, PP, QP or product group after an order was placed
- **THEN** the existing order's items, totals and commission remain unchanged

#### Scenario: Later customer change does not alter orders
- **WHEN** a partner changes the name, company name or an address of an end customer after an order was placed
- **THEN** the existing order's detail view, printed document, mails and CSV export still show the data at submission

#### Scenario: Customer without different delivery address
- **WHEN** an order is created for a customer without delivery address
- **THEN** the order's delivery address equals its billing address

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

## ADDED Requirements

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
