## MODIFIED Requirements

### Requirement: Export order list as CSV
The company SHALL be able to export the full order list of its own company as a downloadable CSV file, including per-order commission columns. For orders with movements the commission SHALL be their sum and the percentage column SHALL stay empty; for legacy orders the stored percentage and value SHALL be used. A commission status column SHALL mark movement-based values as „vorläufig“ and stay empty for legacy orders. A column „Art“ SHALL contain „Eigenbestellung“ or „Kundenbestellung“, and a column „Eigenrabatt“ SHALL contain the discount amount of own orders (sum of undiscounted minus discounted net line totals) and stay empty otherwise.

#### Scenario: Company exports orders
- **WHEN** the company triggers the order CSV export
- **THEN** the system returns a CSV file containing all orders of the own company with date, partner, Kunde, order value, commission percentage (legacy orders only), commission value, commission status („vorläufig“ for movement-based values), status, Art and Eigenrabatt

#### Scenario: Other company's orders absent
- **WHEN** company B exports orders while company A has orders
- **THEN** the file contains no row of company A

#### Scenario: Own order in export
- **WHEN** an own order with net total 40.00 after a discount of 10.00 is exported
- **THEN** its row has Art „Eigenbestellung“, Eigenrabatt 10,00 and commission 0,00

## ADDED Requirements

### Requirement: Own customers in the customer export
The company export of customer master data SHALL mark own customers with origin „Eigenbedarf“. The filtered selection of confirmed portal customers SHALL NOT include own customers.

#### Scenario: Customer workbook
- **WHEN** the company exports current customer master data
- **THEN** own customers appear with origin „Eigenbedarf“ and are absent from the confirmed-portal-customer selection
