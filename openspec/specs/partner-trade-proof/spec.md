# partner-trade-proof Specification

## Purpose

Defines private submission and review of one current partner-company authorization proof without exposing sensitive documents through public asset routes.

## Requirements

### Requirement: Partner submits one current proof
An active authenticated partner SHALL provide one trade-register identifier and upload or replace exactly one current proof for its own Partner record. The identifier SHALL contain ISO country, register type and a 1–64 character value; Austria SHALL use register type `GISA`, while other countries SHALL use `OTHER_TRADE_REGISTER`. Accepted files SHALL be PDF, JPEG or PNG with verified content and at most 10 MiB. Failed validation or storage SHALL leave the previous proof unchanged.

#### Scenario: Valid first upload
- **WHEN** a partner supplies a valid register identifier and uploads an allowed file within the limit
- **THEN** it becomes the current proof with upload timestamp and pending review state

#### Scenario: Valid replacement
- **WHEN** a partner replaces an existing proof
- **THEN** the new proof atomically replaces it, review returns to pending and no history remains available

#### Scenario: Invalid replacement
- **WHEN** size, declared type and verified content do not meet the rules
- **THEN** upload is rejected and the prior proof remains unchanged

#### Scenario: Partner targets another record
- **WHEN** a partner attempts to upload or download proof for another partner
- **THEN** access is denied without revealing whether that proof exists

#### Scenario: Invalid register identifier
- **WHEN** the register country, type or value is missing or Austria uses a type other than `GISA`
- **THEN** submission is rejected and the previous proof remains unchanged

### Requirement: Company reviews proof
Company-role users SHALL view proof metadata, download the current document, and accept or reject that exact version with review timestamp. A review request for a replaced version SHALL fail with a conflict. Partners SHALL see their own review state and rejection reason but SHALL NOT access company-only review administration.

#### Scenario: Company accepts current proof
- **WHEN** a company user accepts the pending current version
- **THEN** that version becomes accepted with reviewer timestamp

#### Scenario: Replacement after acceptance
- **WHEN** a partner replaces an accepted proof
- **THEN** the replacement is pending and the previous acceptance no longer applies

#### Scenario: Stale review after replacement
- **WHEN** company downloaded one version but partner replaced it before the review was submitted
- **THEN** the stale accept or reject request is rejected and the replacement remains pending

#### Scenario: Private download
- **WHEN** an authorized user downloads the current proof
- **THEN** it is returned as an attachment with `Cache-Control: private, no-store` and `X-Content-Type-Options: nosniff`

### Requirement: Proof review does not silently change activation
Proof state SHALL NOT automatically activate or deactivate a partner in this change.

#### Scenario: Proof accepted or rejected
- **WHEN** company changes proof review state
- **THEN** `Partner.active` remains unchanged

### Requirement: Company uploads proof for a partner
Company-role users SHALL upload or replace the one current proof of a partner of their own company, with the same register identifier and file rules as the partner upload. The upload SHALL be allowed for inactive partners. The new proof SHALL be pending review with the company as uploader. Partners SHALL NOT use this endpoint.

#### Scenario: Company uploads first proof
- **WHEN** a company user uploads a valid file and register identifier for its own partner without a current proof and with expected version `NONE`
- **THEN** it becomes the current proof, pending review, with uploader `COMPANY`

#### Scenario: Company replaces current proof
- **WHEN** a company user uploads a valid file with the current version as expected version
- **THEN** the new proof atomically replaces it, review returns to pending and the previous version no longer exists

#### Scenario: Partner role
- **WHEN** a partner calls the company upload endpoint
- **THEN** access is denied

#### Scenario: Invalid company upload
- **WHEN** file or register identifier violate the upload rules
- **THEN** the upload is rejected and the prior proof remains unchanged

#### Scenario: Partner of another company
- **WHEN** a company user uploads for a partner of another company
- **THEN** the request fails as not found and no proof is stored

#### Scenario: Inactive partner
- **WHEN** a company user uploads for an inactive partner
- **THEN** the proof is stored and `Partner.active` remains unchanged

### Requirement: Company upload checks the seen version
A company upload SHALL carry the version the user last saw, `NONE` when no proof existed. A missing precondition SHALL be rejected as invalid; a mismatch with the current state SHALL be rejected with a conflict and leave the proof unchanged.

#### Scenario: Stale company upload
- **WHEN** the partner replaced the proof after the company loaded it, and the company uploads with the old version
- **THEN** the upload is rejected with a conflict and the partner's proof remains current

#### Scenario: Missing precondition
- **WHEN** a company upload omits the expected version
- **THEN** it is rejected as invalid and nothing is stored

#### Scenario: Empty slot taken first
- **WHEN** the partner uploads a first proof after the company loaded the empty state, and the company then uploads with `NONE`
- **THEN** the company upload is rejected with a conflict and the partner's proof remains current

#### Scenario: Two company uploads with the same version
- **WHEN** two company uploads carry the same current version
- **THEN** the first replaces the proof and the second is rejected with a conflict

### Requirement: Company download matches the reviewed version
The company download SHALL accept the expected version; if it no longer matches the current proof the download SHALL be rejected with a conflict.

#### Scenario: Proof replaced before download
- **WHEN** the company downloads with a version that was replaced in the meantime
- **THEN** the download is rejected with a conflict and no file is returned

### Requirement: Uploader is visible
Every proof SHALL expose who uploaded the current version (`PARTNER` or `COMPANY`) to the company and to the owning partner. The attribution SHALL be bound to the version, so any later replacement by a partner, also by an older application version, shows `PARTNER`. Proofs stored before this change SHALL count as partner uploads.

#### Scenario: Partner sees company upload
- **WHEN** the company uploaded the current proof
- **THEN** the partner's proof status shows uploader `COMPANY`

#### Scenario: Existing proof
- **WHEN** a proof has no stored uploader
- **THEN** it is shown with uploader `PARTNER`

#### Scenario: Partner replaces company upload
- **WHEN** the partner replaces a proof the company uploaded
- **THEN** the current proof shows uploader `PARTNER`
