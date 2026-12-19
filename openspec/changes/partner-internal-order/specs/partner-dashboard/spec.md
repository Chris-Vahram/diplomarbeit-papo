## MODIFIED Requirements

### Requirement: Partner dashboard
The system SHALL provide each partner a compact dashboard as the landing screen after login, showing at least total commission, total revenue, order count, enabled-product count, and latest orders. Totals (commission, revenue, order count) are computed only over the partner's own orders with status `fulfilled` — decided 2026-07-03 — and SHALL exclude own orders (purpose `OWN`). Own orders SHALL be shown in a separate figure „Eigenbestellungen“ (count and value of fulfilled own orders in the period). The "latest orders" list itself still shows recent orders of any status and purpose, own orders with the badge „Eigenbestellung“.

#### Scenario: Dashboard is landing screen
- **WHEN** a partner logs in
- **THEN** the dashboard is the first screen shown

#### Scenario: Dashboard metrics
- **WHEN** a partner views the dashboard
- **THEN** total commission, total revenue, order count, enabled-product count, and a list of latest orders are displayed for that partner only

#### Scenario: Scope isolation
- **WHEN** a partner views the dashboard
- **THEN** all figures reflect only that partner's own data

#### Scenario: Own orders separate
- **WHEN** a partner has one fulfilled customer order of 100.00 and one fulfilled own order of 40.00 in the period
- **THEN** revenue shows 100.00, order count 1 and „Eigenbestellungen“ shows 1 order of 40.00

## ADDED Requirements

### Requirement: Own-discount progress on the dashboard
When at least one active commission model of the partner's company has an own-discount threshold, the dashboard SHALL show the partner's cumulative own-purchase PP and per such model either „Eigenrabatt aktiv“ or „Noch <n> PP bis zum Eigenrabatt“.

#### Scenario: Below threshold
- **WHEN** PHYSIOTRON has threshold 15000 and the partner has 12000 cumulative own-purchase PP
- **THEN** the dashboard shows „Noch 3.000 PP bis zum Eigenrabatt“ for PHYSIOTRON
