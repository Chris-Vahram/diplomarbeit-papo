## MODIFIED Requirements

### Requirement: Page management
The partner SHALL be able to add a free page (empty or from a template), rename it, set its menu name and URL segment, mark it online or offline, reorder pages in the navigation by drag & drop, and delete free pages. All of these SHALL change only the shop draft and take effect with the next publication. Mandatory pages SHALL always stay online. Limits from `shop-pages` SHALL be shown before they are hit ("4 von 6 Seiten online").

#### Scenario: Delete free page
- **WHEN** the partner deletes a free page and confirms
- **THEN** the page is removed from the draft and stays public until the shop is published

#### Scenario: Linked page keeps its address
- **WHEN** a button in the draft of another page links to a free page and the partner changes that page's URL segment, marks it offline or deletes it
- **THEN** the system refuses and names the linking pages ("Auf diese Seite verlinkt noch: Startseite.")

#### Scenario: URL segment suggestion
- **WHEN** the partner creates a page titled "Über uns"
- **THEN** the suggested URL segment is "ueber-uns"

### Requirement: Design tab
A separate "Design" tab SHALL let the partner choose all theme colours with a free colour picker (including hex input) and a heading and body font from the curated list and preview the result. Design changes SHALL be saved in the shop draft and published together with the pages by „Shop veröffentlichen“; the tab SHALL NOT offer a separate publish action.

#### Scenario: Unpublished design
- **WHEN** the partner changes the primary colour but does not publish the shop
- **THEN** only the editor preview shows the new colour

### Requirement: Publishing and restore
The builder SHALL offer one action „Shop veröffentlichen“ for the whole shop draft as defined in `shop-publication`, available from every page and the design tab. It SHALL offer „Vorherigen Stand laden“ while a previous snapshot exists. The builder SHALL NOT offer publish, unpublish or restore per page or for the design.

#### Scenario: Publish from any page
- **WHEN** the partner is on the free page „Aktionen“ and clicks „Shop veröffentlichen“
- **THEN** the whole draft including all other pages and the design goes live

#### Scenario: Restore previous state
- **WHEN** the partner chooses „Vorherigen Stand laden“ and confirms
- **THEN** the previous snapshot becomes the draft and the live shop is unchanged

### Requirement: Concurrent editing protection
Every draft save of a page or the design SHALL include the version the editor loaded. If the stored version is newer, the save SHALL be rejected and the editor SHALL offer to reload. Publication SHALL additionally include the shop-draft version (see `shop-publication`).

#### Scenario: Missing version
- **WHEN** a draft save arrives without a version
- **THEN** the system rejects it

#### Scenario: Two tabs
- **WHEN** the same page is saved from two browser tabs
- **THEN** the second save is rejected with "Diese Seite wurde inzwischen geändert. Bitte neu laden."

#### Scenario: Two tabs on different pages
- **WHEN** one tab saves the Startseite and another tab saves „Über uns“
- **THEN** both saves succeed
