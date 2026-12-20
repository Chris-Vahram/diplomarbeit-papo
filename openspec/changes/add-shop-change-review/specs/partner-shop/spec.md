## MODIFIED Requirements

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

### Requirement: Partner shop status page
The partner SHALL see in "Mein Webshop" the shop identifier, the public link, the status (In Bearbeitung, In Prüfung, online, offline with cause), an open submission with its submission time, and the reason of the last rejection until the next submission.

#### Scenario: Live shop
- **WHEN** a partner with a released, reachable shop opens "Mein Webshop"
- **THEN** the page shows status "Online" and the clickable public link

#### Scenario: Change in review
- **WHEN** an online shop has an open submission
- **THEN** the page shows "Online" and „Änderung in Prüfung – eingereicht am …“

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
