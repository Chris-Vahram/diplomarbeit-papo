## ADDED Requirements

### Requirement: Company sees own customers marked
The company end-customer overview and detail SHALL show own customers (origin `SELF`) with the label „Eigenbedarf“ and the owning partner, and SHALL offer a filter to hide them. The company SHALL NOT edit or delete an own customer; changes are made in the partner master data. The server SHALL reject such edits with 409 „Eigenbedarf wird aus den Partnerdaten übernommen.“

#### Scenario: Own customer in company list
- **WHEN** the company opens the end-customer overview
- **THEN** each partner's own customer is listed with „Eigenbedarf“ and has no edit action

#### Scenario: Company edit rejected
- **WHEN** a company user sends an update for an own customer
- **THEN** the request is rejected with 409 and the record is unchanged
