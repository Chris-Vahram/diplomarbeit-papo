## MODIFIED Requirements

### Requirement: Order origin
Every order SHALL have an origin `INTERNAL` (entered in the portal) or `SHOP` (placed in a partner shop). Existing orders SHALL be migrated to `INTERNAL`. Company and partner order lists and details SHALL show the origin; lists SHALL be filterable by origin. Independent of origin every order SHALL have a purpose `CUSTOMER` or `OWN`; existing orders SHALL be migrated to `CUSTOMER`. Own orders SHALL carry the badge „Eigenbestellung“ in lists, details, confirmation and printed document, and order lists SHALL be filterable by purpose.

#### Scenario: Shop order visible to partner
- **WHEN** a shop order is placed in the partner's shop
- **THEN** it appears in the partner's order list with the badge "Shop" and status submitted

#### Scenario: Own order badge and filter
- **WHEN** the company filters its order list by „Eigenbestellung“
- **THEN** only own orders are listed, each with the badge „Eigenbestellung“

### Requirement: Portal orders require legal confirmation
Every portal order creation path (partner order and company manual order) SHALL require a complete confirmation according to `order-legal-confirmation` before an order is stored, except own orders (purpose `OWN`, on both paths), for which no confirmation on behalf of a third party is required and no confirmation record is stored; who entered an own order is stored on the order instead (`partner-own-order`). The check SHALL run after the DOI check and SHALL be shared by both paths.

#### Scenario: Company manual order without confirmation
- **WHEN** the company submits a manual order without all three confirmations
- **THEN** the request is rejected with 400 and no order or commission record is created

#### Scenario: Own order without confirmation
- **WHEN** a partner submits an own order without confirmations
- **THEN** the order is created, the wizard showed no confirmation step and no confirmation record exists

## ADDED Requirements

### Requirement: Own order mails go to the partner only
For an own order the system SHALL send no customer order confirmation and no shipping confirmation to a customer address; the partner SHALL receive exactly one order mail and one shipping mail marked „Eigenbestellung“, including the discount per line.

#### Scenario: One mail on own order
- **WHEN** a partner places an own order
- **THEN** exactly one order mail is queued, addressed to the partner
