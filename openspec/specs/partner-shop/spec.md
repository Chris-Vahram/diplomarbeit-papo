# partner-shop Specification

## Purpose
Public end-customer shop per partner (B-01 foundation): one shop record per partner, company-controlled identifier, release and takedown with reason, computed status with automatic offline rules, and the status views for partner ("Mein Webshop") and company (partner management, signal colours).
## Requirements
### Requirement: One shop record per partner
The system SHALL hold at most one `PartnerShop` per partner. A shop record SHALL be created only when the company enables the webshop for the partner; a new shop SHALL start as not released. Opening „Mein Webshop“ or any partner shop endpoint SHALL NOT create a shop record.

#### Scenario: Enablement creates unreleased shop
- **WHEN** the company enables the webshop for a partner without a shop
- **THEN** the system creates one shop record with status "nicht freigegeben" and the confirmed identifier

#### Scenario: No second shop
- **WHEN** the company enables the webshop again for a partner whose enablement was revoked
- **THEN** the system reuses the existing record with all its data and creates no duplicate

#### Scenario: Partner without enablement
- **WHEN** a partner without enabled webshop requests the partner shop API
- **THEN** the system answers 403 and creates no record

### Requirement: Shop identifier
Each shop SHALL have a platform-unique identifier of 3 to 40 characters consisting of lowercase letters a–z, digits and single hyphens, not starting or ending with a hyphen. The system SHALL suggest it from the partner name (umlauts transliterated, e.g. "ä" → "ae") and append a number if taken. Only the company SHALL set or change it. Reserved words (e.g. `api`, `auth`, `admin`, `shop`, `static`) SHALL be rejected. The partner number SHALL NOT be used as identifier source.

#### Scenario: Suggestion from partner name
- **WHEN** a shop is created for partner "Huemer Elektro GmbH"
- **THEN** the suggested identifier is "huemer-elektro-gmbh"

#### Scenario: Collision
- **WHEN** the suggested identifier already exists
- **THEN** the system suggests the identifier with a numeric suffix, e.g. "huemer-elektro-gmbh-2"

#### Scenario: Partner cannot change identifier
- **WHEN** a partner attempts to change the shop identifier
- **THEN** the system rejects the request with 403

#### Scenario: Invalid identifier
- **WHEN** the company enters "Huemer Shop!" or a reserved word
- **THEN** the system rejects it with an understandable German validation message

### Requirement: Company release and takedown
The company SHALL release a shop only by approving a full-review submission as defined in `shop-change-review`; there SHALL be no release action without submission. The company SHALL be able to take a released shop offline at any time and MUST enter a reason (10–500 characters). The partner SHALL see the reason. The shop SHALL go online again only by approval of a new full-review submission, which clears the reason.

#### Scenario: Release by approval
- **WHEN** the company approves the first submission of a not-released shop
- **THEN** the shop status becomes online and the public route becomes reachable, subject to the automatic offline rules

#### Scenario: No release without submission
- **WHEN** the company opens „Webshop“ for a shop without open submission that was never released
- **THEN** the dialog offers no release action and states „Noch nichts zur Prüfung eingereicht.“

#### Scenario: Takedown requires reason
- **WHEN** the company takes a shop offline without a reason
- **THEN** the system rejects the action

#### Scenario: Partner sees reason
- **WHEN** a partner opens "Mein Webshop" for a shop taken offline
- **THEN** the page shows "Vom Unternehmen offline genommen", the entered reason and the action „Zur Prüfung einreichen“

### Requirement: Automatic offline rules
A released shop SHALL be publicly offline while its partner is inactive or has no enabled and available article. It SHALL become reachable again automatically when the condition ends.

#### Scenario: Inactive partner
- **WHEN** the company deactivates a partner with a released shop
- **THEN** the public shop shows the neutral page "Dieser Shop ist derzeit nicht erreichbar." and HTTP 404 for API calls

#### Scenario: No enabled articles
- **WHEN** a released shop's partner has no enabled available article
- **THEN** the public shop is offline and the partner sees the hint "Keine freigeschalteten Artikel – Shop ist offline."

### Requirement: Partner shop status page
The partner SHALL see in "Mein Webshop" the shop identifier, the public link, the status (In Bearbeitung, In Prüfung, online, offline with cause), an open submission with its submission time, and the reason of the last rejection until the next submission.

#### Scenario: Live shop
- **WHEN** a partner with a released, reachable shop opens "Mein Webshop"
- **THEN** the page shows status "Online" and the clickable public link

#### Scenario: Change in review
- **WHEN** an online shop has an open submission
- **THEN** the page shows "Online" and „Änderung in Prüfung – eingereicht am …“

### Requirement: Company shop overview per partner
The company SHALL see and manage the shop of each partner in the partner management (enablement, identifier, status, release, takedown with reason, revoking the enablement). The partner table SHALL show each partner's shop status at a glance through a "Webshop" button in the status's signal colour; the status of all partners SHALL be loaded in one request.

#### Scenario: Company manages shop
- **WHEN** the company selects "Webshop" for a partner in the partner management
- **THEN** a "Webshop" dialog shows identifier, status and the actions allowed in that status

#### Scenario: Status at a glance
- **WHEN** the company opens the partner management
- **THEN** every partner row shows a "Webshop" button coloured by that partner's shop status, and a partner without enabled webshop counts as "Nicht freigeschaltet"

### Requirement: Shop status signal colours
Shop status SHALL be shown with signal colours consistent with the order status badges: neutral grey for "Nicht freigeschaltet", yellow for "In Bearbeitung" (enabled, never released, no open submission) and "In Prüfung" (never released or taken offline, with open submission), green for "Online", red for every unintended offline status (taken offline by the company, partner inactive, no available articles). An open submission of an online or offline shop SHALL additionally be shown as marker „Änderung in Prüfung“. The colour SHALL never be the only carrier of the status; a German status text SHALL be present.

#### Scenario: Unintended offline is red
- **WHEN** a released shop is offline because its partner has no available article
- **THEN** the partner page, the company dialog and the partner table show the status in red together with the text "Offline – keine Artikel"

#### Scenario: First submission is yellow
- **WHEN** a never released shop has an open submission
- **THEN** its status is shown in yellow with the text "In Prüfung"

#### Scenario: Online with pending change
- **WHEN** an online shop has an open submission
- **THEN** its status is shown in green with "Online" and the marker „Änderung in Prüfung“

#### Scenario: Not enabled is grey
- **WHEN** a partner has no enabled webshop
- **THEN** the partner table shows the status in grey with the text "Nicht freigeschaltet"

### Requirement: Webshop enablement per partner
Only the company SHALL enable the webshop function for a partner. In the "Webshop" dialog the company SHALL confirm or change the suggested identifier before enabling. Enablement SHALL record actor and time. Inactive partners SHALL be enableable; their shop stays offline by the automatic offline rules.

#### Scenario: Enable one partner
- **WHEN** the company opens "Webshop" for a partner without enablement, keeps the suggested identifier and clicks "Webshop freischalten"
- **THEN** the shop record is created, the status becomes "Nicht freigegeben" and the partner sees „Mein Webshop“

#### Scenario: Partner cannot enable
- **WHEN** a partner calls the enablement endpoint
- **THEN** the system rejects the request with 403

### Requirement: Bulk enablement
The company SHALL be able to select several partners in the partner management (including "alle auswählen" for the current filter) and enable the webshop for all of them in one action. Identifiers SHALL be suggested and assigned automatically following the identifier rules. Partners already enabled SHALL be skipped. The result SHALL list how many shops were enabled and which partners were skipped and why.

#### Scenario: Bulk with already enabled partner
- **WHEN** the company bulk-enables five partners of which one is already enabled
- **THEN** four shops are enabled with suggested identifiers and the result names the skipped partner with „bereits freigeschaltet“

#### Scenario: Identifier collision in bulk
- **WHEN** two selected partners lead to the same identifier suggestion
- **THEN** the second one gets the numeric suffix, e.g. "huemer-elektro-gmbh-2"

### Requirement: Revoking the enablement
The company SHALL be able to revoke a partner's webshop enablement after confirmation. A revoked shop SHALL be publicly unreachable like an offline shop, and the partner SHALL no longer see „Mein Webshop“, „Anfragen“ or „Webshop-Statistik“. All shop data (drafts, snapshots, images, inquiries, statistics, identifier) SHALL be kept. Renewed enablement SHALL restore the shop in the state it had before revocation, except that it SHALL be not released. Revocation SHALL record actor and time and SHALL be independent of the takedown with reason.

#### Scenario: Revoke an online shop
- **WHEN** the company revokes the enablement of an online shop
- **THEN** the public shop shows "Dieser Shop ist derzeit nicht erreichbar.", the partner navigation has no webshop entries and the status is "Nicht freigeschaltet"

#### Scenario: Enable again
- **WHEN** the company enables the same partner again
- **THEN** the shop has its previous drafts and images, keeps its identifier and has status "Nicht freigegeben"

### Requirement: Navigation depends on enablement
The partner navigation SHALL show „Mein Webshop“, „Anfragen“ and „Webshop-Statistik“ only while the partner's webshop is enabled. Direct calls of these pages without enablement SHALL lead to the partner dashboard.

#### Scenario: Direct link without enablement
- **WHEN** a partner without enabled webshop opens `/partner/shop`
- **THEN** the portal shows the partner dashboard

