## ADDED Requirements

### Requirement: Catalog prices follow the customer's price zone
After an end customer is selected, the catalog, cart, totals and commission preview SHALL use the prices of the order's price zone (zone `DE` when the customer's delivery country is `DE`, otherwise `AT`). In zone `DE` the cart SHALL show „Preise für Deutschland“, and articles without DE zone SHALL be shown disabled with „Kein Preis für Deutschland“ and SHALL NOT be addable. When the partner returns and selects a customer with another zone, the cart SHALL keep its lines, switch to the new zone's prices and mark lines without a price in the new zone; „Weiter“ SHALL stay disabled until those lines are removed.

#### Scenario: German customer selected
- **WHEN** the partner selects a customer with delivery country `DE` and opens the catalog
- **THEN** prices are DE gross prices, the cart shows „Preise für Deutschland“ and articles without DE zone show „Kein Preis für Deutschland“

#### Scenario: Customer switched to another zone
- **WHEN** the cart contains an article without DE zone and the partner switches to a customer with delivery country `DE`
- **THEN** the line is marked „Kein Preis für Deutschland“, totals exclude it and „Weiter“ is disabled until it is removed

#### Scenario: Preview equals stored order
- **WHEN** a partner submits an order in zone `DE`
- **THEN** the stored order value and commission equal the cart's Gesamtwert and commission preview
