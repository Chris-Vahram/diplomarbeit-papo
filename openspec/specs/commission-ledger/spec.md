# commission-ledger Specification

## Purpose
Provisional commission as append-only movements: one sales movement per order line from PP and the rate of level and commission model, manual corrections with reason, company and partner views, all values marked „vorläufig“ until settlement.
## Requirements
### Requirement: Append-only commission movements
The system SHALL store commission values as movements with account, partner, optional order and order line, kind, signed PP, QP and amount, rate used, level name and model code used, status, reason, optional reference to a reversed movement, creation time and acting user. Movements SHALL NOT be changed or deleted through any endpoint.

#### Scenario: No update or delete
- **WHEN** a company user sends an update or delete request for a movement
- **THEN** the request is rejected and the movement stays unchanged

### Requirement: Order books one sales movement per line
On every order creation path (partner, company manual order, shop) the system SHALL book in the same transaction one `SALE` movement per order line with PP = PP snapshot × quantity, QP = QP snapshot × quantity, rate = sales rate of the partner's current level for the article's model, and amount = PP × rate / 100 rounded half-up to cents. For lines of own orders (purpose `OWN`) the rate and amount SHALL be 0 because the own discount replaces the commission; PP and QP SHALL be booked unchanged. The order's commission SHALL be the sum of its partner movements.

#### Scenario: Commission on PP
- **WHEN** a partner whose level has sales rate 20.00 for VITALSTOFF orders 2 pieces of a VITALSTOFF article with PP 12.50
- **THEN** one movement with PP 25.00, rate 20.00 and amount 5.00 is booked and the order's commission is 5.00

#### Scenario: Mixed models
- **WHEN** an order contains one line of model VITALSTOFF and one of model PHYSIOTRON
- **THEN** each line is booked with the rate of its own model

#### Scenario: Net price irrelevant
- **WHEN** two articles have different net prices but the same PP and model
- **THEN** their movements have the same amount

#### Scenario: Rejected order books nothing
- **WHEN** an order is rejected (inactive partner, unconfirmed customer, missing confirmation, missing own master data, duplicate submit)
- **THEN** no movement is booked

#### Scenario: Own order books no commission
- **WHEN** a partner orders 2 pieces of a VITALSTOFF article with PP 12.50 and QP 5 for themselves
- **THEN** one movement with PP 25.00, QP 10.00, rate 0 and amount 0.00 is booked and its QP count for promotion once the order is fulfilled

### Requirement: Values are provisional
Every movement SHALL carry the status `VORLAEUFIG` until a later settlement sets `ABGERECHNET`. Every view that shows PP, QP or commission from movements SHALL label them as provisional.

#### Scenario: New movement
- **WHEN** an order is booked
- **THEN** all its movements have status `VORLAEUFIG`

#### Scenario: Label in views
- **WHEN** a partner or the company views order commission, movements or dashboard values
- **THEN** the values are marked „vorläufig“

### Requirement: Company books corrections
The company SHALL book a correction on one of its partners with signed PP, QP and/or amount (at least one non-zero) and a reason of 3 to 500 characters, optionally referencing an earlier movement of the same company.

#### Scenario: Negative correction
- **WHEN** the company books amount -5.00 with reason „Teilretoure Bestellung 123“ referencing the sales movement
- **THEN** a `CORRECTION` movement with amount -5.00, the reason and the reference is stored and the partner's totals drop by 5.00

#### Scenario: Empty correction
- **WHEN** all three values are 0
- **THEN** the request is rejected with „Bitte mindestens einen Wert angeben.“

#### Scenario: Missing reason
- **WHEN** the reason is empty
- **THEN** the request is rejected with „Bitte einen Grund angeben.“

#### Scenario: Foreign reference
- **WHEN** the referenced movement belongs to another company
- **THEN** the request returns 404 without booking

### Requirement: Movement views
The company SHALL list all movements of its own partners, filterable by partner, period and kind, with running totals. A partner SHALL list only its own movements, without the acting user. Movements of another company SHALL never be visible.

#### Scenario: Company filters by partner
- **WHEN** the company selects one partner and a period
- **THEN** only that partner's movements in the period and their PP, QP and amount sums are shown

#### Scenario: Partner sees own movements
- **WHEN** a partner opens „Meine Provision“
- **THEN** it sees its own movements with date, order, kind, PP, QP, rate, amount and reason

#### Scenario: Other partner's movements
- **WHEN** a partner requests movements of another partner
- **THEN** none are returned
