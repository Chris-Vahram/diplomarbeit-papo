## MODIFIED Requirements

### Requirement: Page kinds
Each shop SHALL have three page kinds. System pages (Warenkorb, Kasse, Impressum, AGB, Datenschutz, Widerruf) SHALL exist for every shop, SHALL NOT be designable and SHALL NOT count toward page limits. Mandatory pages (Startseite, Artikelübersicht, Artikeldetail) SHALL exist for every shop, SHALL be designable and SHALL NOT be deletable or set offline. Free pages SHALL be optional and designable.

#### Scenario: New shop gets mandatory pages
- **WHEN** a shop record is created
- **THEN** the three mandatory pages exist in the shop draft, filled from the default template, and the first live snapshot contains them

#### Scenario: Mandatory page cannot be deleted
- **WHEN** a request tries to delete the Startseite or set it offline
- **THEN** the system rejects it with "Pflichtseiten können nicht entfernt werden."

### Requirement: Page limits
A shop draft SHALL contain at most 6 designable pages marked online (mandatory plus free) and at most 20 pages in total. Publication SHALL be refused while the draft exceeds a limit.

#### Scenario: Seventh online page
- **WHEN** the partner marks a seventh designable page online in the draft
- **THEN** the system rejects it with "Es können höchstens 6 Seiten gleichzeitig online sein."

#### Scenario: Twenty-first page
- **WHEN** a request would create a 21st page
- **THEN** the system rejects it

### Requirement: Draft and published versions
Each designable page SHALL be part of the shop draft and of the shop snapshots defined in `shop-publication`. A page SHALL have no own published or previous version. Public visitors SHALL only see pages of the live snapshot that are marked online there.

#### Scenario: Draft not public
- **WHEN** a page has draft changes that were not published with the shop
- **THEN** visitors still see the page as contained in the live snapshot

#### Scenario: New free page
- **WHEN** the partner creates a free page and marks it online but does not publish the shop
- **THEN** the page is absent from the public shop and its URL returns the uniform 404

### Requirement: Navigation and page URLs
The shop navigation SHALL be generated from the pages marked online in the live snapshot, in their order there, using their menu names. Each page SHALL have a URL segment unique within the shop draft (lowercase, digits, hyphens); the Startseite SHALL be the shop root.

#### Scenario: Navigation lists online pages only
- **WHEN** a free page is marked offline in the live snapshot
- **THEN** it does not appear in the public navigation

#### Scenario: Renamed menu entry
- **WHEN** the partner changes a menu name in the draft without publishing
- **THEN** the public navigation keeps the old menu name
