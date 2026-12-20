## ADDED Requirements

### Requirement: Import article classifications
Article import SHALL accept optional columns “Besitz qualifiziert” and “Einschulung erforderlich” with values Offen, Ja, Nein or empty. It SHALL preserve the values independently, validate ownership qualification with an active company Fachbereich and reject invalid cells as row errors.

#### Scenario: Explicit values
- **WHEN** a valid new article row has both columns with explicit independent choices
- **THEN** the resulting article stores each choice independently

#### Scenario: Legacy file
- **WHEN** either optional column is missing or empty
- **THEN** the corresponding value remains unclassified

#### Scenario: Qualified without Fachbereich
- **WHEN** Besitz qualifiziert is Ja and the row has no active local Fachbereich
- **THEN** the row is rejected and no article is created

#### Scenario: Invalid choice
- **WHEN** a classification cell has an unknown nonblank value
- **THEN** the row is rejected and other valid rows can be imported
