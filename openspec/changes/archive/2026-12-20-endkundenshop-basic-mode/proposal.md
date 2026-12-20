## Why

The shop builder gives partners many freedoms; every freedom means administration and review effort for the company. Companies need a simplified mode that limits what partners may change, configured once by the company and applied equally to all partner shops of that company (explore session 19./20.12.2026). Partners in the simplified mode must see a builder with only what they may actually change, without greyed-out controls.

## What Changes

- New permission matrix in „Shop-Einstellungen“ with 15 points (Gestaltungsstil, Farben, Schriften, Farben je Abschnitt, Vorlagen, Struktur, Layout, Texte, Bilder, Artikelauswahl, Ansprechpartner, Eigene Seiten, Navigation, SEO, Anfrageformular). Each point has one mode — „Firma legt fest“, „Partner mit Freigabe“, „Partner frei“ — and a company default.
- A column switch sets „Freigabe nötig“ for all partner-editable points at once.
- Two presets at the top: **Basic** (Basic-Light: Texte, Artikelauswahl and Ansprechpartner editable with review, everything else set by the company) and **Advanced** (everything free without review, as today). Choosing a preset sets modes and review flags after confirmation; afterwards every point can be changed individually; the preset shown is derived („Angepasst“ if no preset matches).
- Defaults: values for design points, a catalogue template per mandatory page for structure, layout, texts and images, a maximum of free pages (0–3), on/off for the inquiry form.
- Placeholders `{Partnername}`, `{E-Mail}`, `{Telefon}`, `{Ort}` in texts, filled from the partner master data, so a Basic shop works without partner input.
- Locking is non-destructive: the effective shop is resolved from partner values and company settings on every read; partner values of locked points are kept and return when the point is unlocked.
- Default changes take effect immediately in all shops after confirmation („Betrifft 37 Shops“); defaults must pass the design assistant's contrast rules.
- The server refuses draft changes to points set by the company. Every block, page and theme field belongs to exactly one point; this assignment feeds the review requirement of `add-shop-change-review`.
- The builder shows only what the partner may change (palette, toolbar, fields, design tab, page management, template picker, setup dialog) and, if anything is hidden, the sentence „Weitere Gestaltung legt Ihr Unternehmen fest.“ If nothing is editable, „Mein Webshop“ offers only preview and submission.
- Existing companies start with every point „Partner mit Freigabe“ (shown as „Angepasst“), so every change is reviewed as before and nothing changes for them.

## Capabilities

### New Capabilities

- `shop-permissions`: Permission points with three modes, defaults, presets, column switch, placeholders, effective-shop resolution, server enforcement, field-to-point assignment, immediate effect of defaults.

### Modified Capabilities

- `shop-builder`: Builder shows only permitted elements and options, hint sentence, „Mein Webshop“ without builder when nothing is editable.

## Impact

- Backend `shop`: `ShopSettings` (permission matrix and defaults), point assignment for `ShopBlockType`/`ShopBlockField`/theme/page metadata, resolver used by public read, review view and builder preview, `ShopPermissionPolicy` implementation replacing the interim policy, draft-save validation, template blocks with stable keys, placeholder rendering.
- Frontend: „Shop-Einstellungen“ permission section with presets, builder components (`block-palette.js`, `block-properties.js`, `design-panel.js`, `page-manager.js`, `template-picker.js`, `setup-dialog.js`, `shop-builder.js`), shop renderer for placeholders, „Mein Webshop“.
- Depends on `unify-shop-publication`, `add-shop-enablement`, `add-shop-change-review` (settings page, diff, policy hook).
