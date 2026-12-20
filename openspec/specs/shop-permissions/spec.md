# shop-permissions Specification

## Purpose
Die Firma legt fest, was Partner in ihrem Webshop selbst ändern dürfen: 15 Punkte mit den Modi „Firma legt fest“, „Partner mit Freigabe“ und „Partner frei“, die Vorgaben Basic und Advanced, Firmenstandards und Platzhalter. Gesperrte Punkte werden für Besucher, Builder und Prüfung aus den Firmenvorgaben aufgelöst, ohne die Werte der Partner zu löschen, und serverseitig durchgesetzt.
## Requirements
### Requirement: Permission points with three modes
„Shop-Einstellungen“ SHALL contain the permission points Gestaltungsstil, Farben, Schriften, Farben je Abschnitt, Vorlagen, Struktur, Layout, Texte, Bilder, Artikelauswahl, Ansprechpartner, Eigene Seiten, Navigation, SEO and Anfrageformular. Each point SHALL have exactly one mode: „Firma legt fest“, „Partner mit Freigabe“ or „Partner frei“. The settings SHALL apply equally to all partner shops of the company. The page SHALL show the modes as a switch „Partner darf ändern“ and a checkbox „Freigabe nötig“ that is only available while the switch is on.

#### Scenario: Review flag needs permission
- **WHEN** the company switches „Partner darf ändern“ off for „Farben“
- **THEN** the point's mode is „Firma legt fest“ and its checkbox „Freigabe nötig“ is not available

### Requirement: Column switch for review
A switch above the column „Freigabe nötig“ SHALL set or clear the review flag of all points whose „Partner darf ändern“ is on.

#### Scenario: Require review everywhere
- **WHEN** the company turns the column switch on while Texte and Bilder are partner-editable
- **THEN** Texte and Bilder are „Partner mit Freigabe“ and points set by the company stay unchanged

### Requirement: Presets
The page SHALL offer the presets Basic and Advanced at the top. Basic SHALL set Texte, Artikelauswahl and Ansprechpartner to „Partner mit Freigabe“ and all other points to „Firma legt fest“, with Eigene Seiten 0. Advanced SHALL set all points to „Partner frei“, with Eigene Seiten 3. Choosing a preset SHALL ask for confirmation if it changes any mode and SHALL NOT change defaults. The shown preset SHALL be derived from the modes: Basic or Advanced if all modes match, otherwise „Angepasst“. A company without stored settings SHALL have every point set to „Partner mit Freigabe“ with Eigene Seiten 3, so every change is reviewed as before; its preset SHALL show „Angepasst“.

#### Scenario: Preset then individual change
- **WHEN** the company chooses Basic and then sets „Artikelauswahl“ to „Partner frei“
- **THEN** the preset shows „Angepasst“ and all other points keep the Basic modes

#### Scenario: Existing company
- **WHEN** a company that never saved shop settings opens „Shop-Einstellungen“
- **THEN** every point is „Partner mit Freigabe“, „Angepasst“ is shown and every change of its partners still needs review

### Requirement: Company defaults
Each point SHALL have a company default: Gestaltungsstil a form, Farben the five theme colours, Schriften heading and body font, Vorlagen one catalogue template per mandatory page (which also defines structure, layout, texts and images of that page), Artikelauswahl „alle Artikel“ for article grids and the first three enabled articles for featured articles, Ansprechpartner the partner master data, Eigene Seiten a maximum of 0–3 online free pages, Navigation the template's menu names and order, SEO empty fields, Anfrageformular on or off. Farben je Abschnitt SHALL have no default; while set by the company, block colour overrides SHALL be ignored.

#### Scenario: Default template for Basic
- **WHEN** Struktur is set by the company with default template „Handwerk“ for the Startseite
- **THEN** every Startseite of the company's shops has the block structure of „Handwerk“

### Requirement: Placeholders from partner master data
Texts in templates, defaults and partner-editable fields SHALL support the placeholders `{Partnername}` (display name), `{E-Mail}`, `{Telefon}` and `{Ort}`, filled from the partner's master data on rendering and escaped like all text. Unknown placeholders SHALL be rejected on save with the name of the placeholder. An empty master-data value SHALL render as empty text.

#### Scenario: Greeting
- **WHEN** the default Startseite contains „Willkommen bei {Partnername}“ and the partner is „Huemer Elektro GmbH“
- **THEN** visitors see „Willkommen bei Huemer Elektro GmbH“

#### Scenario: Master data changed
- **WHEN** the company changes the partner's phone number
- **THEN** the shop shows the new number without republication

### Requirement: Effective shop resolution
The public shop, the builder preview and the review view SHALL render the effective shop: for each point set by the company the company default, for each partner-editable point the partner value, and the default where the partner has no value. Locking a point SHALL NOT delete partner values; unlocking SHALL make them effective again. Free pages beyond the allowed maximum SHALL be offline in the effective shop and kept in the draft.

#### Scenario: Lock and unlock colours
- **WHEN** the company sets Farben from „Partner frei“ to „Firma legt fest“ and later back
- **THEN** the shop first shows the company colours and afterwards the partner's own colours again

#### Scenario: Free pages after lock
- **WHEN** a partner has two online free pages and the company sets Eigene Seiten to 0
- **THEN** the free pages disappear from the public shop and remain in the partner's draft

### Requirement: Immediate effect of defaults
Saving changed modes or defaults SHALL take effect in all shops of the company immediately without review, after a confirmation naming the number of enabled shops („Betrifft 37 Shops“). Saving SHALL be refused while the default colours produce a Blocker of the design assistant's contrast rule.

#### Scenario: Unreadable default
- **WHEN** the company sets text and background default to nearly the same colour
- **THEN** saving is refused with the contrast explanation

### Requirement: Server enforcement
The server SHALL refuse a draft save that changes a point set by the company with „Diese Einstellung legt Ihr Unternehmen fest.“, regardless of the client. Changes to partner-editable points in the same save SHALL NOT be applied partially.

#### Scenario: Manipulated request
- **WHEN** a partner of a Basic company sends a draft save that changes the primary colour
- **THEN** the server refuses the save and nothing is stored

### Requirement: Field-to-point assignment
Every block field, common layout field, block operation (add, remove, move, duplicate), theme field and page metadata field SHALL belong to exactly one permission point. The review requirement of `shop-change-review` SHALL use this assignment and the point's mode. An automated test SHALL fail if a field of the block schema or theme has no assigned point.

#### Scenario: New block field without point
- **WHEN** a developer adds a block field without assigning a point
- **THEN** the test suite fails and, at runtime, changes to that field require review

