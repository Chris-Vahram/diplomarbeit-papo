## MODIFIED Requirements

### Requirement: Company manages partners
The company SHALL be able to create, view, edit, and manage its own partner records centrally, including partner master data, the current career level, and an active/inactive status (`Partner.active`). Partners of other companies SHALL be invisible and unchangeable.

#### Scenario: Create partner
- **WHEN** the company submits a new partner with valid master data
- **THEN** the system stores the partner for the caller's company at career level rank 1 and shows a success confirmation

#### Scenario: Partner list shows level
- **WHEN** the company opens the partner list
- **THEN** each partner shows its current career level

#### Scenario: Deactivate partner
- **WHEN** the company sets `Partner.active` to false
- **THEN** the partner can no longer log in or create orders (see auth-access-control)

#### Scenario: Foreign partner
- **WHEN** a company user lists partners or opens, edits, deactivates, or manages logins, trade proof, enablements, customers, shop, career level or commission movements of a partner of another company
- **THEN** that partner is absent from the list and every id-based request returns 404 without change

## REMOVED Requirements

### Requirement: Manual partner creation starts with five percent commission
**Reason**: The partner commission percentage is replaced by career levels.
**Migration**: New partners start at rank 1; the level is changed in the partner dialog with a reason.
