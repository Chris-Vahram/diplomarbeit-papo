## ADDED Requirements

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
