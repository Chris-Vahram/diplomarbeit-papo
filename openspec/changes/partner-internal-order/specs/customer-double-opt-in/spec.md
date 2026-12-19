## MODIFIED Requirements

### Requirement: Order block until DOI confirmation
The system SHALL reject every order for a portal end customer whose status is not `DOI_BESTAETIGT`, both for partner orders and company manual orders, with status 409 and the German message „Bestellung erst nach Bestätigung durch den Endkunden möglich.“ No order, order item, commission record or e-mail SHALL be created in that case. The partner's own customer (origin `SELF`) SHALL need no double opt-in and SHALL get no DOI status, DOI mail, reminder, expiry or deletion.

#### Scenario: Order for unconfirmed customer
- **WHEN** a partner submits an order for a customer in `DOI_OFFEN` or `DOI_ABGELAUFEN`
- **THEN** the request is rejected with 409 and the German message, and nothing is persisted

#### Scenario: Order for confirmed customer
- **WHEN** a partner submits a valid order for a customer in `DOI_BESTAETIGT`
- **THEN** the order is created as before

#### Scenario: Own order without DOI
- **WHEN** a partner with complete master data submits an order for their own customer
- **THEN** the order is created without any DOI check
