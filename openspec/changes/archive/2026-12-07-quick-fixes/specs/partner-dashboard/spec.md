## ADDED Requirements

### Requirement: Chart cards name their period
The "Top-Endkunden" and "Bestellstatus" cards on the partner dashboard SHALL show in their title the period their data is based on. For a preset the title SHALL contain the preset name and its start and end date, for a custom Von/Bis range the two dates, and without a range the text "Gesamter Zeitraum". The "Top-Endkunden" card SHALL state that it is based on the order value of all orders in the period, regardless of status.

#### Scenario: Preset selected
- **WHEN** the partner selects "Dieser Monat" on 04.12.2026
- **THEN** both card titles contain "Dieser Monat (01.12.–04.12.2026)"

#### Scenario: Custom range selected
- **WHEN** the partner applies Von 01.11.2026 and Bis 15.11.2026
- **THEN** both card titles contain "01.11.2026 – 15.11.2026"

#### Scenario: No range selected
- **WHEN** the partner selects "Gesamter Zeitraum"
- **THEN** both card titles contain "Gesamter Zeitraum"

#### Scenario: Top-Endkunden basis is visible
- **WHEN** the partner opens the dashboard
- **THEN** the "Top-Endkunden" card shows "Bestellwert aller Bestellungen" and its ranking still includes orders of every status in the period
