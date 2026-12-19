## MODIFIED Requirements

### Requirement: Per-order commission calculation
For each order the system SHALL calculate the commission from PP: one sales movement per order line with PP × quantity × the sales rate of the partner's current career level for the article's commission model, rounded half-up to cents per line (see commission-ledger). The order's commission SHALL be the sum of these movements. Commission records created before this rule (percentage of the net order value) SHALL NOT be recalculated and SHALL remain the commission of their orders.

#### Scenario: Commission created
- **WHEN** an order is created
- **THEN** the system books one sales movement per line linked to the order and its partner, containing PP, QP, rate used, level and model used, and amount

#### Scenario: Commission independent of VAT and net price
- **WHEN** an order line has PP 50.00 at a sales rate of 10.00 percent
- **THEN** the line's commission is 5.00 regardless of net price and USt

#### Scenario: No rate configured
- **WHEN** the partner's level has no rate for the article's model, or the article has no model
- **THEN** the line is booked with rate 0 and amount 0.00 and the order is accepted

#### Scenario: Historic records unchanged
- **WHEN** the application starts after this change with existing commission records
- **THEN** their stored basis and values remain unchanged and are still shown as the commission of their orders

### Requirement: Commission visibility
The company SHALL view commission of all orders of its own partners; a partner SHALL view commission only for its own orders. Commission of another company SHALL NOT be visible. Commission from movements SHALL be labelled provisional.

#### Scenario: Partner views own commission
- **WHEN** a partner opens its orders
- **THEN** the commission derived from each of its orders is visible and labelled „vorläufig“ for orders with movements

#### Scenario: Company sees only own commission
- **WHEN** a company user views orders, dashboard or commission export
- **THEN** only commission of the own company's partners is included

## REMOVED Requirements

### Requirement: Partner commission percentage
**Reason**: The company's model calculates commission from PP with rates per career level and commission model (Pflichtenheft §6, §10; feedback point 8). A single percentage per partner no longer exists.
**Migration**: Partners are assigned to rank 1 „Stufe 1“ of their company; the company enters models and rates in „Karrierestufen“. The stored `commission_percent` column stays unused; legacy commission records keep their values.
