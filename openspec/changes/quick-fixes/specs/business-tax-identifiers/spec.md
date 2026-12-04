## ADDED Requirements

### Requirement: Form explains the alternative to a UID
The tax-identifier form SHALL label the national tax-number type as "Steuernummer (Finanzamt)" and SHALL show a hint that businesses without a UID (for example small businesses) select the tax-office number instead. The identifier itself SHALL remain required; stored type values SHALL NOT change.

#### Scenario: Company creates a partner without UID
- **WHEN** a company user opens the partner creation form
- **THEN** the "Steuerart" field offers "Umsatzsteuer-ID (UID)" and "Steuernummer (Finanzamt)" and shows the hint for businesses without a UID

#### Scenario: Partner saved with Steuernummer
- **WHEN** the company user selects "Steuernummer (Finanzamt)", country `AT` and a valid nine-digit number
- **THEN** the partner is saved with type `NATIONAL_TAX_ID` and no UID

#### Scenario: Tax identifier left empty
- **WHEN** the company user leaves the tax-identifier value empty
- **THEN** the partner is not saved and a German message says the value is required
