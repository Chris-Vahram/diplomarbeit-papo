## ADDED Requirements

### Requirement: Person name on a partner login
The company SHALL be able to store the name of a person (up to 120 characters, no control characters) with a partner login of its own partners when linking it and later. A login without a name SHALL be treated and shown as a shared login. Only company users SHALL change the name.

#### Scenario: Personal login linked
- **WHEN** the company links a login with a name
- **THEN** the dialog shows the name, the login works like any other login of the partner and existing logins stay unchanged

#### Scenario: Name corrected
- **WHEN** the company changes the name of a login
- **THEN** new confirmations use the new name and confirmed instructions keep the old one

#### Scenario: Name change and removal at the same time
- **WHEN** one company user changes the name while another removes the login
- **THEN** the login stays removed

#### Scenario: Removed login linked again
- **WHEN** the company links a removed login again
- **THEN** the name entered now applies, and without a name the login is a shared login

#### Scenario: Another person
- **WHEN** the company opens the name of a login for editing
- **THEN** the dialog states that another person needs an own login

#### Scenario: Foreign company
- **WHEN** a company user reads or changes a login of another company's partner
- **THEN** the system returns 404 and changes nothing

#### Scenario: Last login removed
- **WHEN** the company is about to remove the only active login of a partner
- **THEN** the dialog warns that nobody of this partner can sign in afterwards

## MODIFIED Requirements

### Requirement: Partner form and API without Keycloak username field
The partner forms and the ordinary partner API SHALL NOT expose a Keycloak username or OIDC subject. Login bindings SHALL be managed only through a separate company-only operation: list, add for a given subject, change the person name of an active binding, and revoke. Each binding SHALL record creation and revocation time and the acting company user, and revoked bindings SHALL stay as history. Subjects SHALL be displayed as escaped text.

#### Scenario: Create/edit form shows no Keycloak field
- **WHEN** the company opens the "Neuer Partner" or "Partner bearbeiten" form
- **THEN** no Keycloak username or OIDC-subject input is shown

#### Scenario: Partner API payloads carry no Keycloak username
- **WHEN** the company reads or writes ordinary partner master data, or a partner edits its own profile
- **THEN** the representation contains no `keycloakUsername` or `oidcSubject` attribute

#### Scenario: Company binds a login
- **WHEN** the company adds a valid, unused subject in the partner's "Logins" dialog
- **THEN** the binding is stored for that partner with time and acting user, and the dialog lists it

#### Scenario: Invalid subject
- **WHEN** the company adds a subject that is blank, longer than 255 characters or contains whitespace
- **THEN** the request is rejected with 400

#### Scenario: Duplicate subject
- **WHEN** the company adds a subject already active for the same partner or used by another partner
- **THEN** the request is rejected with 409 "Dieses Login ist bereits mit einem Partner verknüpft." and no binding changes

#### Scenario: Revoked subject of the same partner
- **WHEN** the company adds a subject of this partner that was revoked before
- **THEN** the binding is active again

#### Scenario: Company removes a login
- **WHEN** the company revokes a binding
- **THEN** that subject can no longer resolve to any partner, also not through the transitional fallback, and other bindings stay unchanged

#### Scenario: Login of another partner
- **WHEN** the company revokes or changes a login id under a partner it does not belong to
- **THEN** the system responds 404 and no binding changes

#### Scenario: Only company may manage bindings
- **WHEN** an unauthenticated user or a partner calls the binding operations
- **THEN** access is denied with 401 or 403 respectively
