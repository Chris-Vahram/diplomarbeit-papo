## MODIFIED Requirements

### Requirement: Existing Endkunde selection is deliberate
The shared order form SHALL require the user to choose an existing Endkunde explicitly and SHALL NOT silently preselect the first customer. The form SHALL NOT offer a new-customer mode; portal Endkunden that are not `DOI_BESTAETIGT` SHALL be shown with their DOI status but SHALL NOT be selectable. This behavior SHALL apply to partner order creation and company manual-order creation.

#### Scenario: Existing-customer mode opens
- **WHEN** an order form opens
- **THEN** the customer field shows a disabled German prompt and no Endkunde id is selected

#### Scenario: Submission without an existing customer
- **WHEN** the user submits without choosing an Endkunde
- **THEN** the browser blocks submission and shows a German validation message asking for an Endkunde

#### Scenario: Explicit customer selection
- **WHEN** the user chooses an existing confirmed Endkunde and submits an otherwise valid order
- **THEN** the selected Endkunde id is included and order creation proceeds normally

#### Scenario: Unconfirmed customer not selectable
- **WHEN** the customer list contains an Endkunde in `DOI_OFFEN` or `DOI_ABGELAUFEN`
- **THEN** that Endkunde is shown with its status and cannot be chosen for the order

### Requirement: Partner-driven order creation
A partner SHALL be able to create an order for a selected, DOI-confirmed end customer containing one or more enabled articles, each with a quantity.

#### Scenario: Create multi-line order
- **WHEN** a partner selects a confirmed end customer, adds several enabled articles with quantities, and submits
- **THEN** the system stores the order with one order item per article line and computes the order value

#### Scenario: Invalid order submission
- **WHEN** a partner submits an order with no articles or an invalid quantity
- **THEN** the system rejects the submission and shows an understandable validation message

#### Scenario: Unconfirmed end customer
- **WHEN** a partner submits an order for an end customer without DOI confirmation
- **THEN** the system rejects the submission with „Bestellung erst nach Bestätigung durch den Endkunden möglich.“
