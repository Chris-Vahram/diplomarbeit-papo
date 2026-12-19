## MODIFIED Requirements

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
