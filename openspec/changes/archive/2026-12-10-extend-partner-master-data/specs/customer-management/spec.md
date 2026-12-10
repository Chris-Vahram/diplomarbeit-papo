## MODIFIED Requirements

### Requirement: Partner can create an end customer from the overview
The partner-only page "Meine Endkunden" SHALL provide an action to create an end customer independently of an order. The form SHALL require a last name, a complete address and an e-mail address, SHALL accept optional first name and telephone number, and SHALL require the four checkboxes defined in `customer-double-opt-in`. A submitted form SHALL create the end customer for the authenticated partner only with status `DOI_OFFEN` and SHALL show the new entry in the overview without requiring a page reload.

#### Scenario: Partner creates an end customer from the overview
- **WHEN** an authenticated partner submits valid end-customer data with all four checkboxes from "Meine Endkunden"
- **THEN** the system creates the end customer for that partner and shows it in the overview with "Noch keine Bestellung" and „Wartet auf Bestätigung“

#### Scenario: Required end-customer data is missing
- **WHEN** a partner submits the creation form without a last name, a complete address or an e-mail address
- **THEN** the form prevents submission and keeps entered valid values visible for correction

#### Scenario: Partner isolation on standalone creation
- **WHEN** a partner creates an end customer from the overview
- **THEN** the end customer is associated with the authenticated partner resolved server-side and is not visible to another partner

#### Scenario: Optional contacts and later reuse
- **WHEN** a partner saves a customer with valid required fields and no first name or phone
- **THEN** creation succeeds without creating an order, and that customer can be selected for a later order once it is confirmed

#### Scenario: Complete address validation
- **WHEN** last name, e-mail, „Straße und Hausnummer“, postal code, city or country is missing or blank in a direct creation request
- **THEN** the API rejects it with status 400 and no new customer is persisted

#### Scenario: Wrong role or inactive partner
- **WHEN** an unauthenticated user or company user requests the customer list or creation endpoint
- **THEN** access is denied with 401 or 403 respectively
- **AND** an authenticated inactive partner's creation request is denied with 403 without saving a customer
