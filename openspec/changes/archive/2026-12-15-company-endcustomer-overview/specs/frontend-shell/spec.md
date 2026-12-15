## ADDED Requirements

### Requirement: Company navigation includes „Endkunden“
The company sidebar SHALL contain the primary entry „Endkunden“ linking to `#/company/customers`, placed directly after „Partnerverwaltung“. The partner sidebar SHALL keep „Meine Endkunden“.

#### Scenario: Company opens navigation
- **WHEN** a company user views the sidebar
- **THEN** the entry „Endkunden“ appears directly after „Partnerverwaltung“ and opens the end-customer overview

#### Scenario: Partner navigation unchanged
- **WHEN** a partner views the sidebar
- **THEN** no entry „Endkunden“ is shown and „Meine Endkunden“ remains
