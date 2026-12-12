## ADDED Requirements

### Requirement: Portal orders require legal confirmation
Every portal order creation path (partner order and company manual order) SHALL require a complete confirmation according to `order-legal-confirmation` before an order is stored. The check SHALL run after the DOI check and SHALL be shared by both paths.

#### Scenario: Company manual order without confirmation
- **WHEN** the company submits a manual order without all three confirmations
- **THEN** the request is rejected with 400 and no order or commission record is created

### Requirement: Orders store legal text versions
Every new order, portal or shop, SHALL store the versions of the AGB and Widerrufsbelehrung valid for it: for portal orders the confirmed versions, for shop orders the company's current versions at order time. Orders created before this change SHALL keep empty versions.

#### Scenario: Shop order
- **WHEN** a visitor places a shop order
- **THEN** the stored order carries the company's current AGB and Widerrufsbelehrung versions
