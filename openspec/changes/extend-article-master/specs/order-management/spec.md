## MODIFIED Requirements

### Requirement: Order storage
The system SHALL store per order at least: order identifier, order date, assigned partner, end customer, ordered articles with quantities (order items with snapshots of gross unit price, net unit price, tax rate, PP, QP and product group at the time of ordering), order status, derived gross order value, derived net order value and derived tax amount.

#### Scenario: Order record completeness
- **WHEN** an order is created
- **THEN** the stored order contains all listed fields and each order item keeps the gross and net unit price, tax rate, PP, QP and product group at time of order

#### Scenario: Later price change does not alter orders
- **WHEN** the company changes an article's price, tax rate, PP, QP or product group after an order was placed
- **THEN** the existing order's items, totals and commission remain unchanged

## ADDED Requirements

### Requirement: Orders use price zone AT
Every order SHALL snapshot the article's price zone AT values. The DE zone is stored on articles only until a later change selects the zone per order.

#### Scenario: Article with DE zone ordered
- **WHEN** a partner orders an article that has AT net 10.00 / 20 % and DE net 9.50 / 19 %
- **THEN** the order item stores net 10.00, tax rate 20 and gross 12.00

### Requirement: Legacy order lines keep their arithmetic
Order items created before net snapshots existed SHALL keep no net, PP, QP or product-group snapshot. Order totals of old and new items SHALL be derived from the gross snapshot in the same way, so the stored totals do not change and an older version reads new orders correctly.

#### Scenario: Legacy order line unchanged
- **WHEN** an order from before this change has 3 pieces at gross 12.99 and 20 percent with stored net value 32.48
- **THEN** after the change its details and receipt still show net 32.48 and its item has no net, PP, QP or product-group snapshot
