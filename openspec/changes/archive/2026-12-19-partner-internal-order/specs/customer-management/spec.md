## MODIFIED Requirements

### Requirement: Customer origin
Every Kunde SHALL have an origin `PORTAL`, `SHOP` or `SELF`. Existing records SHALL be migrated to `PORTAL`. A shop order SHALL always create a new Kunde owned by the shop's partner with origin `SHOP`, including the e-mail address; it SHALL NOT match or modify existing Kunde records. Origin `SELF` SHALL be used only for the partner's own customer „Eigenbedarf“ (`partner-own-order`). The partner customer list SHALL show the origin.

#### Scenario: Repeat shop customer
- **WHEN** the same person orders twice in a shop
- **THEN** two Kunde records with origin "Shop" exist and no existing record was changed

#### Scenario: Shop customer stays partner-scoped
- **WHEN** a shop order creates a Kunde
- **THEN** only the shop's partner (and the company via the order) can see it

#### Scenario: Own customer origin
- **WHEN** a partner views „Meine Endkunden“
- **THEN** their own customer is shown with the origin label „Eigenbedarf“

## ADDED Requirements

### Requirement: Own customer pinned and protected
In „Meine Endkunden“ the own customer SHALL always be listed first, independent of sorting, filters for dormancy and search, labelled „Eigenbedarf“ and offering „Für mich bestellen“. Partners SHALL NOT edit or delete it; edit and delete actions SHALL be hidden and the server SHALL reject them with 409 „Eigenbedarf wird aus Ihren Stammdaten übernommen.“ The dormancy marker SHALL NOT apply to it. Missing master data SHALL show „Stammdaten ergänzen“ with a link to the partner's own data.

#### Scenario: Pinned on top
- **WHEN** the partner sorts „Meine Endkunden“ by name descending
- **THEN** „Eigenbedarf“ remains the first row

#### Scenario: Edit rejected
- **WHEN** a partner sends an update or delete for their own customer
- **THEN** the request is rejected with 409 and the record is unchanged
