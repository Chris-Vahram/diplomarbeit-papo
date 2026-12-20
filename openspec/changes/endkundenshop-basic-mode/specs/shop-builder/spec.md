## ADDED Requirements

### Requirement: Builder shows only permitted options
The builder SHALL show only elements and options the partner may change under the company's shop settings; nothing SHALL be shown disabled. In particular: without Struktur the palette and the move, duplicate and delete actions SHALL be absent; without Layout the layout fields; without Texte the text fields and in-place editing; without Bilder image fields, alt texts and the image library; without Farben je Abschnitt the colour section and „Auf Design zurücksetzen“; without any of Gestaltungsstil, Farben and Schriften the „Design“ tab, otherwise only its permitted parts; without Vorlagen the template picker, „Vorlage ansehen“ and the setup dialog; without Eigene Seiten adding free pages; without Navigation menu name, URL segment and reordering; without SEO the SEO fields. Pages without any editable element SHALL have no miniature on „Mein Webshop“.

#### Scenario: Basic builder
- **WHEN** a partner of a company with preset Basic opens the builder
- **THEN** there is no palette, no design tab and no page management, and the partner can edit the texts of the existing sections and choose featured articles

#### Scenario: No disabled controls
- **WHEN** Bilder is set by the company
- **THEN** the properties panel of a Hero block shows no image field at all

### Requirement: Hint about company settings
If the builder hides anything because of the company's shop settings, it SHALL show once in the sidebar the sentence „Weitere Gestaltung legt Ihr Unternehmen fest.“ Without hidden elements the sentence SHALL NOT appear.

#### Scenario: Advanced company
- **WHEN** all points are „Partner frei“
- **THEN** the builder shows no hint sentence

### Requirement: Shop without editable points
If no point is partner-editable, „Mein Webshop“ SHALL NOT offer „Shop bearbeiten“ and SHALL show a preview of the effective shop, the hint sentence and the actions to submit or publish according to `shop-change-review`.

#### Scenario: Everything set by the company
- **WHEN** all points of a never released shop are „Firma legt fest“
- **THEN** „Mein Webshop“ shows the preview and „Zur Prüfung einreichen“ but no builder
