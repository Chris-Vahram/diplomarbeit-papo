## ADDED Requirements

### Requirement: Company uploads proof for a partner
Company-role users SHALL upload or replace the one current proof of a partner of their own company, with the same register identifier and file rules as the partner upload. The upload SHALL be allowed for inactive partners. The new proof SHALL be pending review with the company as uploader. Partners SHALL NOT use this endpoint.

#### Scenario: Company uploads first proof
- **WHEN** a company user uploads a valid file and register identifier for its own partner without a current proof and with an empty expected version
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
A company upload SHALL carry the version the user last saw, empty when no proof existed. A mismatch with the current state SHALL be rejected with a conflict and leave the proof unchanged.

#### Scenario: Stale company upload
- **WHEN** the partner replaced the proof after the company loaded it, and the company uploads with the old version
- **THEN** the upload is rejected with a conflict and the partner's proof remains current

### Requirement: Uploader is visible
Every proof SHALL expose who uploaded the current version (`PARTNER` or `COMPANY`) to the company and to the owning partner. Proofs stored before this change SHALL count as partner uploads.

#### Scenario: Partner sees company upload
- **WHEN** the company uploaded the current proof
- **THEN** the partner's proof status shows uploader `COMPANY`

#### Scenario: Existing proof
- **WHEN** a proof has no stored uploader
- **THEN** it is shown with uploader `PARTNER`
