## Purpose

Record which eligible partner instructed a customer and provide one traceable confirmation per relevant service.

## ADDED Requirements

### Requirement: Identify a relevant service
The system SHALL use agreed order-time facts to identify each instruction service once within its company.

#### Scenario: Relevant set component
- **WHEN** a set contains an instruction-relevant component and the same order event arrives twice
- **THEN** the component appears in the case and no duplicate service is created

#### Scenario: Excluded own purchase
- **WHEN** the agreed device own-purchase discount exclusion applies
- **THEN** no commission-relevant case or bonus handoff is produced

### Requirement: Assign only eligible partners
The system SHALL assign an eligible seller first and otherwise require an eligible replacement in the same company and Fachbereich.

#### Scenario: Seller eligible without crown
- **WHEN** 4C confirms the seller is entitled without a recent repetition
- **THEN** the case is assigned to the seller

#### Scenario: Seller ineligible
- **WHEN** the seller is not eligible
- **THEN** the case requires assignment and the seller's sales share remains unchanged

#### Scenario: Reassignment
- **WHEN** the former assignee submits a stale confirmation after a valid reassignment
- **THEN** the confirmation is rejected without changing the case, sending mail or releasing a bonus

#### Scenario: Foreign case
- **WHEN** a user requests another company's case or proof
- **THEN** the system returns 404 without exposing case or customer information

#### Scenario: Another partner of the same company
- **WHEN** an uninvolved partner requests case details, customer data or evidence directly by ID
- **THEN** the system returns 404 and reveals no data

### Requirement: Confirm and document instruction
The system SHALL require the assigned eligible instructor's confirmation with online or uploaded paper evidence and SHALL notify the customer after confirmation.

#### Scenario: Confirmation retried
- **WHEN** a valid confirmation is submitted twice for the same service
- **THEN** only one confirmation, one customer notification request and one logical handoff exist

#### Scenario: Missing evidence
- **WHEN** neither a completed online form nor valid paper proof exists
- **THEN** no confirmed service is handed off

#### Scenario: Mail delivery fails
- **WHEN** notification delivery fails after confirmation
- **THEN** the failure is visible for retry and the confirmation remains recorded

#### Scenario: Customer does not respond
- **WHEN** the instructor has confirmed with valid proof and the customer never acknowledges the email
- **THEN** the absence of customer acknowledgement does not block the handoff

### Requirement: Check eligibility before unsuccessful closure
The pilot SHALL reject explicit closure while any partner in the company qualifies for the area.

#### Scenario: An eligible substitute exists
- **WHEN** the seller is unavailable and another partner qualifies
- **THEN** closure fails with 409 and produces no outcome

### Requirement: Preserve a single result and correction
The pilot SHALL expose one durable original per company and service key, with at most one separate correction recording actor, reason and time. Only identical retries of the same action and actor may return the same event.

#### Scenario: Correction after either terminal outcome
- **WHEN** the company corrects a confirmed or unsuccessfully closed service at its current revision
- **THEN** the original remains visible alongside the correction and no new assignment or release is possible

#### Scenario: Concurrent corrections
- **WHEN** two different corrections race
- **THEN** one succeeds and the other returns 409
