## MODIFIED Requirements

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
