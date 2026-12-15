## MODIFIED Requirements

### Requirement: Customer scoping per partner
Each Kunde record SHALL be owned by the partner who created it. A partner SHALL only see, select and edit Kunde records they themselves created; partners SHALL NOT see, select or edit another partner's customers. The company SHALL see all Kunde records owned by its own partners through the company end-customer overview defined in `company-customer-management`, and through the detail of their orders; it SHALL NOT see Kunde records of another company's partners.

#### Scenario: Partner selects from own customer list only
- **WHEN** a partner opens the "select existing customer" list while creating an order
- **THEN** only Kunde records created by that partner are shown

#### Scenario: Company views a customer via an order
- **WHEN** the company views an order
- **THEN** the linked Kunde's data is visible as part of that order's detail (company sees all orders, and therefore all linked Kunden through them)

#### Scenario: Company views customers without orders
- **WHEN** a partner of the company has an end customer without any order
- **THEN** the company sees this customer in its end-customer overview

## ADDED Requirements

### Requirement: Last change of an end customer
Every successful edit of an end customer by the company or by the owning partner SHALL store the time, the role (`COMPANY` or `PARTNER`) and the login subject of the change on the customer. Creation, DOI transitions, reminders and automatic deletion steps SHALL NOT change these values. Customers never edited after this capability SHALL have no last-change values and SHALL be shown as „keine Angabe“. When the last change was made by the company, the partner's edit dialog SHALL show „Zuletzt von der Firma geändert am <Datum>“. The login subject SHALL NOT be shown to the partner.

#### Scenario: Company edit is recorded
- **WHEN** the company edits a customer
- **THEN** time, role `COMPANY` and the company user's login subject are stored on the customer

#### Scenario: Partner sees company change
- **WHEN** the partner opens „Bearbeiten“ for a customer last changed by the company
- **THEN** the dialog shows „Zuletzt von der Firma geändert am“ with the date

#### Scenario: Partner edit overwrites the marker
- **WHEN** the partner edits that customer afterwards
- **THEN** the stored role becomes `PARTNER` and the company hint is no longer shown

#### Scenario: DOI confirmation does not count as change
- **WHEN** a customer confirms its DOI link
- **THEN** the last-change values stay unchanged
