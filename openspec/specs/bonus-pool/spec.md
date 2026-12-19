# bonus-pool Specification

## Purpose
One bonus pool account per company with inflows, uses and corrections as separate bookings, balance and history; visible to the company only.
## Requirements
### Requirement: Company bonus pool account
Each company SHALL have one bonus pool. The company SHALL book inflows and uses with a positive amount and a reason of 3 to 500 characters, and corrections with a signed amount and a reason. The pool SHALL show balance and full history (date, kind, amount, reason, user, reference). A use SHALL be rejected if it exceeds the balance.

#### Scenario: Book inflow
- **WHEN** the company books an inflow of 30.00 with reason „Bonus ohne berechtigte Person, Bestellung 77“
- **THEN** the balance increases by 30.00 and the history shows the entry

#### Scenario: Use exceeds balance
- **WHEN** the balance is 20.00 and the company books a use of 25.00
- **THEN** the request is rejected with „Der Pool reicht dafür nicht aus.“

#### Scenario: Inflows and uses separable
- **WHEN** the company filters the history by kind
- **THEN** inflows, uses and corrections are listed and summed separately

### Requirement: Pool visible to the company only
The pool SHALL be visible only to company users of the own company. No partner endpoint or view SHALL expose pool balance or history.

#### Scenario: Partner request
- **WHEN** a partner calls a pool endpoint
- **THEN** access is denied

#### Scenario: Other company
- **WHEN** company B opens its pool while company A has bookings
- **THEN** company B sees none of them
