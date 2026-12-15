## MODIFIED Requirements

### Requirement: Customer profile
A logged-in customer SHALL maintain a profile with Nachname, first name, address, e-mail and phone, which prefills the checkout. The country of the address SHALL be the same selection „Österreich“/„Deutschland“ as in the checkout, stored as `AT`/`DE`; other values SHALL be rejected with 400 „Bitte ein gültiges Land wählen.“

#### Scenario: Prefilled checkout
- **WHEN** a logged-in customer opens the checkout
- **THEN** the form is prefilled from the profile and editable

#### Scenario: Profile country
- **WHEN** a customer selects „Deutschland“ in the profile and saves
- **THEN** the profile stores `DE` and the checkout preselects „Deutschland“
