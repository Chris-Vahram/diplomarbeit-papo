## MODIFIED Requirements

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

### Requirement: Company shop overview per partner
The company SHALL see and manage the shop of each partner in the partner management (enablement, identifier, status, release, takedown with reason, revoking the enablement). The partner table SHALL show each partner's shop status at a glance through a "Webshop" button in the status's signal colour; the status of all partners SHALL be loaded in one request.

#### Scenario: Company manages shop
- **WHEN** the company selects "Webshop" for a partner in the partner management
- **THEN** a "Webshop" dialog shows identifier, status and the actions allowed in that status

#### Scenario: Status at a glance
- **WHEN** the company opens the partner management
- **THEN** every partner row shows a "Webshop" button coloured by that partner's shop status, and a partner without enabled webshop counts as "Nicht freigeschaltet"

### Requirement: Shop status signal colours
Shop status SHALL be shown with signal colours consistent with the order status badges: neutral grey for "Nicht freigeschaltet", green for "Online" (as "Abgeschlossen"), yellow for the deliberately offline status "Nicht freigegeben" (as "Eingereicht"), red for every unintended offline status (taken offline by the company, partner inactive, no available articles). The colour SHALL never be the only carrier of the status; a German status text SHALL be present.

#### Scenario: Unintended offline is red
- **WHEN** a released shop is offline because its partner has no available article
- **THEN** the partner page, the company dialog and the partner table show the status in red together with the text "Offline – keine Artikel"

#### Scenario: Not released is yellow
- **WHEN** a shop is enabled but has not been released yet
- **THEN** its status is shown in yellow with the text "Nicht freigegeben"

#### Scenario: Not enabled is grey
- **WHEN** a partner has no enabled webshop
- **THEN** the partner table shows the status in grey with the text "Nicht freigeschaltet"

## ADDED Requirements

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
