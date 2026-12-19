# partner-own-order Specification

## Purpose
TBD - created by archiving change partner-internal-order. Update Purpose after archive.
## Requirements
### Requirement: Own customer per partner
Every partner SHALL own exactly one end-customer record with origin `SELF`, called „Eigenbedarf“. It SHALL be created automatically when a partner is created or imported and once at startup for every existing partner without one. Its customer type, company name, salutation, first and last name, e-mail, phone and billing address SHALL be mirrored from the partner master data in the same transaction whenever the partner is saved (by the company, by the partner's self-edit or by import). Customer type SHALL be „Firma“ when the partner has a company name, otherwise „Privat“; language SHALL be DE. The own customer SHALL never be matched, merged or reused for another partner.

#### Scenario: New partner gets own customer
- **WHEN** the company creates partner "Anna Huber"
- **THEN** exactly one end customer with origin `SELF` owned by that partner exists and shows the name "Anna Huber"

#### Scenario: Partner data change is mirrored
- **WHEN** the company changes the partner's street to "Hauptstraße 5"
- **THEN** the own customer shows "Hauptstraße 5" right after the save

#### Scenario: Startup migration is idempotent
- **WHEN** the application starts twice with existing partners
- **THEN** every partner has exactly one own customer

### Requirement: Own order needs complete master data
An order for the own customer SHALL be rejected with status 409 and „Bitte zuerst Ihre Stammdaten ergänzen.“ while the partner has no e-mail, no phone or no billing address with street, postal code, city and country AT or DE. Nothing SHALL be persisted in that case.

#### Scenario: Missing phone
- **WHEN** a partner without phone number submits an own order
- **THEN** the request is rejected with 409 and the German message and no order or movement exists

### Requirement: Own order by the partner or the company
The partner SHALL place own orders in the portal, and the company SHALL place them on the partner's behalf as a manual order, for example after a phone call. Both paths SHALL follow the same rules for discount, threshold, commission and master data; neither SHALL require the legal confirmation on behalf of a third party. The order SHALL store who entered it (role partner or company, login and time) and order details SHALL show it; partners SHALL see only the role. The mail to the partner SHALL say when the company entered the order on their behalf. A shop order for an own customer SHALL be rejected with 400 „Eigenbestellungen sind im Webshop nicht möglich.“ An order for the own customer SHALL get purpose `OWN`. When the company orders for a partner with incomplete master data, the request SHALL be rejected with 409 „Bitte zuerst die Stammdaten des Partners ergänzen.“

#### Scenario: Company enters own order
- **WHEN** the company submits a manual order for the own customer of a partner with complete master data and no confirmation
- **THEN** the order is created with purpose `OWN`, the line discount of the partner's level, commission 0, entered by role company with the company login, and the partner mail says „in Ihrem Namen erfasst“

#### Scenario: Company and incomplete partner data
- **WHEN** the company submits a manual order for the own customer of a partner without phone number
- **THEN** the request is rejected with 409 „Bitte zuerst die Stammdaten des Partners ergänzen.“ and nothing is persisted

#### Scenario: Partner sees who entered it
- **WHEN** the partner opens an own order the company entered
- **THEN** the details show „Erfasst von: Firma“ without the company login

### Requirement: Own-discount rate resolution
For each line of an own order the system SHALL determine the discount rate from the partner's current level and the article's commission model at order time: the own-discount rate of that cell if set, otherwise its sales rate, otherwise 0. An article without commission model SHALL get rate 0. If the model has an own-discount threshold and the partner's cumulative own-purchase PP before this order are below it, the rate SHALL be 0.

#### Scenario: Empty own-discount rate follows the sales rate
- **WHEN** level 1 × VITALSTOFF has sales rate 20.00 and no own-discount rate and a level-1 partner orders a VITALSTOFF article for themselves
- **THEN** the line gets discount rate 20.00

#### Scenario: Override
- **WHEN** the cell has sales rate 20.00 and own-discount rate 25.00
- **THEN** the line gets discount rate 25.00

#### Scenario: Below threshold
- **WHEN** PHYSIOTRON has threshold 15000 and the partner has 14000 cumulative own-purchase PP
- **THEN** a PHYSIOTRON line of their own order gets discount rate 0

#### Scenario: Order reaching the threshold
- **WHEN** a partner with 14000 cumulative PP places an own order with 2000 PP of PHYSIOTRON
- **THEN** that order gets rate 0 and only orders after its fulfilment can be discounted

### Requirement: Cumulative own-purchase PP
The cumulative own-purchase PP of a partner SHALL be the current start value plus the PP snapshot × quantity of all lines of their own orders with status `fulfilled`, over all commission models together (§10.2 counts PP from own-purchase orders, not per model). Withdrawals and returns SHALL NOT yet reduce the sum.

#### Scenario: Only fulfilled own orders count
- **WHEN** a partner has start value 10000, a fulfilled own order with 3000 PP and a submitted own order with 4000 PP
- **THEN** their cumulative own-purchase PP are 13000

#### Scenario: Customer orders do not count
- **WHEN** the partner has a fulfilled order for another end customer with 5000 PP
- **THEN** the cumulative own-purchase PP do not change

### Requirement: PP start value with history
The company SHALL be able to set a historical PP start value (≥ 0, two decimals) per partner of its own company with a mandatory reason. Every change SHALL be stored with previous and new value, reason, acting user and time and SHALL be shown as history. A partner SHALL see their start value, cumulative own-purchase PP and, per model with threshold, the remaining PP read-only, and SHALL NOT change them.

#### Scenario: Set start value
- **WHEN** the company sets 12000 with reason "Altaufträge bis 2026"
- **THEN** the value applies immediately and the history shows 0 → 12000 with reason, user and time

#### Scenario: Missing reason
- **WHEN** the company saves a start value without reason
- **THEN** the save is rejected with „Bitte einen Grund angeben.“

#### Scenario: Partner cannot change
- **WHEN** a partner calls the start value endpoint to change it
- **THEN** access is denied

### Requirement: Discounted price snapshot
Each own-order line SHALL store the applied discount rate and the discounted net unit price = net unit price × (1 − rate / 100), rounded half up to four decimals; gross unit price and line totals SHALL be derived from the discounted net price with the line's tax rate as for other orders. The undiscounted net unit price SHALL stay stored. Later changes of rates, thresholds, level or start value SHALL NOT change stored lines. Lines of customer orders SHALL have no discount rate.

#### Scenario: Discount on the invoice
- **WHEN** a partner with discount rate 20.00 orders 1 piece with net price 50.0000 for themselves
- **THEN** the line stores net price 50.0000, discount 20.00, discounted net price 40.0000 and the order total is based on 40.0000

#### Scenario: Later rate change
- **WHEN** the company changes the rate after the own order was placed
- **THEN** the stored line keeps discount 20.00

### Requirement: Applied discount marks the line for the instruction process
A line with an applied discount rate greater than 0 SHALL be recognizable from the stored line alone so that the instruction process creates no commission-relevant instruction case and no training bonus for it.

#### Scenario: Discounted device purchase
- **WHEN** an own order line for an article requiring instruction is stored with discount 15.00
- **THEN** the line's applied discount is 15.00 and readable without the current article or rate matrix

### Requirement: Discount shown before submitting
In the company manual order form an own order SHALL show the same discount rate, discounted price and threshold notice per line, and no confirmation block. In the order wizard, cart and review step the partner SHALL see for an own order per line the discount rate and the discounted price, and the notice „Eigenbestellung – Eigenrabatt wird abgezogen.“ Lines below a threshold SHALL show „Kein Eigenrabatt: noch <n> PP bis zur Schwelle.“ The values shown SHALL be recalculated by the server on submit.

#### Scenario: Wizard shows discount
- **WHEN** a partner selects „Eigenbedarf“ and adds a VITALSTOFF article with discount 20.00
- **THEN** the cart shows 20 % Eigenrabatt and the discounted price

