## ADDED Requirements

### Requirement: Company records trainings
The company SHALL record trainings for its own partners per Fachbereich of its own company with a date and a kind `GRUNDSCHULUNG` or `WIEDERHOLUNG`, and SHALL delete wrong entries. Training dates SHALL NOT lie in the future. Partners and other companies SHALL NOT read or change them.

#### Scenario: Record basic training
- **WHEN** the company records a `GRUNDSCHULUNG` in Fachbereich "MF" on 01.03.2026 for its partner
- **THEN** the entry is stored and the training state for "MF" is `GRUNDSCHULUNG`

#### Scenario: Repetition without basic training
- **WHEN** the company records a `WIEDERHOLUNG` in a Fachbereich without an earlier or same-day `GRUNDSCHULUNG`
- **THEN** the request is rejected with "Zuerst eine Grundschulung eintragen." and nothing is stored

#### Scenario: Future date
- **WHEN** the training date is after today
- **THEN** the request is rejected and nothing is stored

#### Scenario: Delete basic training a repetition depends on
- **WHEN** a Fachbereich has basic trainings in January and June and a repetition in March, and the company deletes the January entry
- **THEN** the deletion is rejected and the entries remain

#### Scenario: Event of another partner
- **WHEN** the company deletes an event id that belongs to another partner of the same company or to another company
- **THEN** the request fails as not found and nothing changes

#### Scenario: Foreign partner or Fachbereich
- **WHEN** the request references a partner or Fachbereich of another company
- **THEN** it fails as not found and nothing is stored

#### Scenario: Partner role
- **WHEN** a partner calls the training endpoints
- **THEN** access is denied

### Requirement: Training state per Fachbereich
The system SHALL derive per partner and Fachbereich the state `KEINE` (no basic training), `GRUNDSCHULUNG` (basic training, no repetition within the last 365 days) or `AKTUELL` (basic training and a repetition within the last 365 days, the "Krönchen"), using the current date in Europe/Vienna. The state SHALL NOT be stored.

#### Scenario: No training
- **WHEN** a partner has no basic training in "R"
- **THEN** the state for "R" is `KEINE`

#### Scenario: Recent repetition
- **WHEN** a partner has a basic training and a repetition 100 days ago in "SP"
- **THEN** the state for "SP" is `AKTUELL`

#### Scenario: Old repetition
- **WHEN** the latest repetition in "SP" was 400 days ago
- **THEN** the state for "SP" is `GRUNDSCHULUNG`

### Requirement: Company records ownership of qualifying goods
The company SHALL record for its own partner the ownership of an article of its own company that is qualifying at recording time, with a start date not after today and status `AKTIV`; the Fachbereich of the article SHALL be stored with the ownership. For the pilot the company SHALL record a proof reference after a manual check and SHALL NOT create ownership automatically from a purchase or loan. The company SHALL end an active ownership with an end date between start date and today (status `BEENDET`). There SHALL be at most one active ownership per partner and article.

#### Scenario: Record ownership
- **WHEN** the company records ownership of a qualifying article in Fachbereich "V" since 01.02.2026
- **THEN** the ownership is active and listed for the partner

#### Scenario: Non-qualifying article
- **WHEN** the article is not marked as qualifying goods
- **THEN** the request is rejected and nothing is stored

#### Scenario: Second active ownership
- **WHEN** the partner already has an active ownership of the same article
- **THEN** the request is rejected with a conflict

#### Scenario: End ownership
- **WHEN** the company ends an active ownership on 01.06.2026
- **THEN** its status is `BEENDET` with that end date

#### Scenario: Future start or invalid end
- **WHEN** the start date is after today, or the end date is before the start date or after today
- **THEN** the request is rejected and nothing changes

#### Scenario: End twice
- **WHEN** the company ends an ownership that is already ended
- **THEN** the request is rejected with a conflict and the first end date remains

#### Scenario: Ownership of another partner
- **WHEN** the company ends an ownership id that belongs to another partner of the same company or to another company
- **THEN** the request fails as not found and nothing changes

#### Scenario: Article changed later
- **WHEN** an article with recorded ownership is later moved to another Fachbereich or loses the flag
- **THEN** the ownership keeps its stored Fachbereich and is marked for review in the company view and cannot justify new assignment while pending

#### Scenario: Catalog state is restored
- **WHEN** an active ownership was marked for review and the article or Fachbereich later returns to its original state
- **THEN** the ownership still requires review and cannot provide entitlement

#### Scenario: Manual pilot recheck
- **WHEN** the company ends the affected record and creates a new ownership with a valid proof reference for the currently qualifying article
- **THEN** the old record is retained and the new record is evaluated for entitlement

### Requirement: Training entitlement per Fachbereich
A partner SHALL be entitled to train customers in a Fachbereich only if the partner is active, the Fachbereich is active, the partner has a basic training in that Fachbereich and at least one active ownership stored for that Fachbereich whose start date is not after today and that is not pending review. The crown SHALL have no effect on entitlement. The company SHALL see per Fachbereich the state, the active ownerships and the entitlement with the missing condition.

#### Scenario: All conditions met
- **WHEN** an active partner has a basic training and an active qualifying ownership in "MF"
- **THEN** the partner is entitled in "MF"

#### Scenario: Training without goods
- **WHEN** a partner has a basic training in "MF" but no active qualifying ownership in "MF"
- **THEN** the partner is not entitled in "MF" and the reason names the missing goods

#### Scenario: Goods in another Fachbereich
- **WHEN** the only active qualifying ownership belongs to Fachbereich "V"
- **THEN** the partner is not entitled in "MF"

#### Scenario: Inactive Fachbereich
- **WHEN** the Fachbereich "MF" is deactivated
- **THEN** no partner is entitled in "MF" and the reason names the inactive Fachbereich

#### Scenario: Inactive partner
- **WHEN** the partner is deactivated
- **THEN** the partner is not entitled in any Fachbereich and trainings and ownerships remain stored
