## ADDED Requirements

### Requirement: Form explains the alternative to a UID
The tax-identifier form SHALL show "Steuerart" as its first field, starting on "Bitte auswählen" without a preselected type, and SHALL label the national tax-number type as "Steuernummer (Finanzamt)". The value field SHALL be labelled after the chosen type ("UID-Nummer" or "Steuernummer") and SHALL accept input only after a type is chosen. The form SHALL show a hint that businesses without a UID (for example small businesses) select the tax-office number instead. The identifier itself SHALL remain required; stored type values SHALL NOT change.

#### Scenario: Company creates a partner without UID
- **WHEN** a company user opens the partner creation form
- **THEN** the "Steuerart" field shows "Bitte auswählen", offers "Umsatzsteuer-ID (UID)" and "Steuernummer (Finanzamt)", and the hint for businesses without a UID is shown

#### Scenario: Value label follows the type
- **WHEN** the company user selects "Umsatzsteuer-ID (UID)" or "Steuernummer (Finanzamt)"
- **THEN** the value field is enabled and labelled "UID-Nummer" or "Steuernummer"

#### Scenario: No type chosen
- **WHEN** the company user saves without choosing a "Steuerart"
- **THEN** the partner is not saved

#### Scenario: Partner saved with Steuernummer
- **WHEN** the company user selects "Steuernummer (Finanzamt)", country `AT` and a valid nine-digit number
- **THEN** the partner is saved with type `NATIONAL_TAX_ID` and no UID

#### Scenario: Tax identifier left empty
- **WHEN** the company user leaves the tax-identifier value empty
- **THEN** the partner is not saved and a German message says the value is required
