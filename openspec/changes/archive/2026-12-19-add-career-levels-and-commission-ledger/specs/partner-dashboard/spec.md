## ADDED Requirements

### Requirement: Points, level and provisional commission on the partner dashboard
The partner dashboard SHALL show a card „Punkte und Provision“ with the current career level, the progress to the next level, and the sums of PP, QP and commission of the partner's own movements created in the selected period. The card SHALL show the notice „Vorläufige Werte: PP, QP und Provisionen können sich bis zur endgültigen Provisionsabrechnung durch Rücktritte, Retouren, Stornos und Korrekturen verändern.“ The existing totals keep their fulfilled-only convention.

#### Scenario: Period sums
- **WHEN** a partner selects „Dieser Monat“
- **THEN** the card shows PP, QP and commission of its own movements created this month, including corrections

#### Scenario: Notice always visible
- **WHEN** the partner opens the dashboard, with or without movements
- **THEN** the notice „Vorläufige Werte: …“ is shown on the card

#### Scenario: No movements
- **WHEN** the partner has no movements in the period
- **THEN** the card shows 0 for PP, QP and commission and still shows level and progress
