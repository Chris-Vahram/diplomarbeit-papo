## MODIFIED Requirements

### Requirement: Publish gating
Publishing the shop SHALL be refused while any page of the shop draft or the draft theme has Blocker findings; the server SHALL re-evaluate blocker rules over the whole draft. With Warnung findings, publishing SHALL require an explicit confirmation listing them grouped by page. Tipps SHALL NOT affect publishing.

#### Scenario: Blocker on one page prevents publish
- **WHEN** the partner publishes the shop while a free page has a contrast blocker
- **THEN** the server rejects the publication, nothing goes live and the editor lists the blocker with the page name

#### Scenario: Warning confirmation
- **WHEN** the partner publishes the shop with one Warnung on the Startseite
- **THEN** a dialog lists the warning under „Startseite“ and publishing proceeds only after "Trotzdem veröffentlichen"
