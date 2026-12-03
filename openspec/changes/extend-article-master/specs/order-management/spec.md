## MODIFIED Requirements

### Requirement: Order storage
The system SHALL store per order at least: order identifier, order date, assigned partner, end customer, ordered articles with quantities (order items with snapshots of gross unit price, net unit price, tax rate, PP, QP and product group at the time of ordering), order status, derived gross order value, derived net order value and derived tax amount. Orders SHALL use price zone AT; the DE zone is stored on articles only.

#### Scenario: Order record completeness
- **WHEN** an order is created
- **THEN** the stored order contains all listed fields and each order item keeps the gross and net unit price, tax rate, PP, QP and product group at time of order

#### Scenario: Later price change does not alter orders
- **WHEN** the company changes an article's price, tax rate, PP, QP or product group after an order was placed
- **THEN** the existing order's items, totals and commission remain unchanged

#### Scenario: Article with DE zone ordered
- **WHEN** a partner orders an article that has AT net 10.00 / 20 % and DE net 9.50 / 19 %
- **THEN** the order item stores net 10.00, tax rate 20 and gross 12.00

#### Scenario: Existing order items migrated
- **WHEN** the application starts on a database whose order items have no net snapshot
- **THEN** each such item gets the net unit price derived from its gross snapshot and tax rate, PP, QP and product group stay empty, and the order totals are unchanged
