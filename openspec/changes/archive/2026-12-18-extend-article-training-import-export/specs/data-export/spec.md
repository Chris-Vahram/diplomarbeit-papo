## ADDED Requirements

### Requirement: Export article classifications
The company article template SHALL include and describe both optional classification columns. The article export SHALL contain text Offen, Ja or Nein reflecting their independent stored values, using the corresponding import headers.

#### Scenario: Round trip
- **WHEN** a company exports an article and imports its row with a new number and valid Fachbereich
- **THEN** both classification values remain unchanged
