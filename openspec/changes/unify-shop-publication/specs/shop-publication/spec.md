## ADDED Requirements

### Requirement: Shop draft and shop snapshots
Each shop SHALL have one shop draft consisting of the design and all designable pages with their blocks, menu name, URL segment, navigation order, online flag and SEO fields. Publication SHALL create an immutable shop snapshot of the whole draft. The system SHALL keep the live snapshot and the previous live snapshot. Public visitors SHALL only see the live snapshot.

#### Scenario: Draft change not public
- **WHEN** the partner changes the heading of the Startseite and the primary colour without publishing
- **THEN** visitors still see the live snapshot with the old heading and colour

#### Scenario: Snapshot is immutable
- **WHEN** the partner edits a page after publishing
- **THEN** the live snapshot stays byte-for-byte unchanged

### Requirement: Whole-shop publication
The partner SHALL publish the whole shop draft with one action „Shop veröffentlichen“. Publication SHALL replace the live snapshot by a snapshot of the current draft and keep the replaced live snapshot as previous snapshot. Individual pages or the design SHALL NOT be publishable on their own.

#### Scenario: Pages and design together
- **WHEN** the partner changed the Startseite, a free page and the design and clicks „Shop veröffentlichen“
- **THEN** all three changes become visible to visitors at the same time

#### Scenario: Unchanged draft
- **WHEN** the partner publishes a draft that equals the live snapshot
- **THEN** the system refuses with „Es gibt keine Änderungen zum Veröffentlichen.“ and the previous snapshot stays unchanged

### Requirement: Consistent draft at publication
Publication SHALL include the shop-draft version the editor loaded. If any page or the design was saved after that version, publication SHALL be refused with „Der Shop wurde inzwischen geändert. Bitte neu laden.“ Publication SHALL wait for pending autosaves of the editor.

#### Scenario: Other tab saved meanwhile
- **WHEN** a second tab saves the Startseite after the first tab loaded the shop and the first tab publishes
- **THEN** the system refuses the publication and nothing goes live

### Requirement: Load previous state
The partner SHALL be able to load the previous live snapshot into the draft with „Vorherigen Stand laden“ after confirmation („Ihr aktueller Entwurf wird ersetzt.“). Loading SHALL NOT change the live snapshot; the loaded state goes live only by a regular publication.

#### Scenario: Restore via draft
- **WHEN** the partner loads the previous state
- **THEN** the draft equals the previous snapshot, visitors still see the live snapshot and the builder offers „Shop veröffentlichen“

### Requirement: Change indicator
„Mein Webshop“ and the builder SHALL show whether the draft differs from the live snapshot („Unveröffentlichte Änderungen“) or not („Alles veröffentlicht“).

#### Scenario: After editing
- **WHEN** the partner saves any draft change
- **THEN** „Mein Webshop“ shows „Unveröffentlichte Änderungen“
