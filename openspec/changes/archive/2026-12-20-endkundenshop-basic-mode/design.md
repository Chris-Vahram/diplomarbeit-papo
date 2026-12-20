## Context

After `unify-shop-publication`, `add-shop-enablement` and `add-shop-change-review` a shop has draft rows, immutable snapshots, a diff engine with a `ShopPermissionPolicy` hook (interim: everything needs review) and a company page „Shop-Einstellungen“ backed by `ShopSettings`. The builder currently offers every option of `block-schema.js` and the design tab to every partner.

Decisions of the explore session 19./20.12.2026: Basic-Light instead of a builder-less Basic; presets set modes and review flags and can be overridden per point; 15 aspect points valid for all pages; structure default = catalogue template; placeholders from master data; hint sentence „Weitere Gestaltung legt Ihr Unternehmen fest.“; nothing greyed out in the builder; locking is non-destructive; defaults take effect immediately with confirmation and contrast check; unassigned fields require review.

## Goals / Non-Goals

**Goals:**
- One uniform model `point → (mode, default)` stored per company.
- Non-destructive, render-time resolution of the effective shop.
- Server-side enforcement independent of the UI.
- A builder that adapts its UI to the matrix.

**Non-Goals:**
- A company-authored master shop with own default texts and images (later change; defaults come from catalogue templates and placeholders).
- Per-partner exceptions from the company settings.
- Roles for company staff.
- Restricting individual block types (covered by Struktur for now).

## Decisions

### 1. Storage in `ShopSettings`

`ShopSettings` gains `permissions` as JSON `{point: {mode, default}}`, validated against a `ShopPermissionPoint` enum with value types per point (form, colour map, font pair, template id per mandatory page, article rule, integer 0–3, boolean). Missing entries resolve to „Partner mit Freigabe“ with the Advanced defaults, so companies without settings keep reviewing every change as before (decided 20.12.2026: Advanced itself stays free without review). The preset is never stored; `ShopPresets.derive(permissions)` returns BASIC, ADVANCED or CUSTOM. Presets only set modes (and Eigene Seiten maximum); defaults stay.

### 2. Field-to-point assignment as code

`ShopPermissionPoint` lists its members: theme keys (`form` → Gestaltungsstil; `colors.*` → Farben; fonts → Schriften), common block fields (`spacing`, `background` → Layout; `colors` → Farben je Abschnitt), block fields by kind (text → Texte, except `email`/`phone`/`name`/`role` of contact-person → Ansprechpartner; image + `alt` → Bilder; category/articles → Artikelauswahl; choice fields such as `align`, `columns`, `imagePosition`, `width`, `size`, `divider` → Layout; `buttonPage` → Navigation), block operations → Struktur, page create/delete/online of free pages → Eigene Seiten, `menuName`/`segment`/`position` → Navigation, SEO fields → SEO, presence of inquiry-form blocks → Anfrageformular. A test iterates `ShopBlockType`, `ShopBlockField.COMMON` and theme keys and fails on unassigned entries. The frontend receives the resolved list of editable fields per block type from the server instead of duplicating the table.

### 3. Effective-shop resolver

`ShopResolver.resolve(snapshotOrDraft, settings, partner)` produces the rendered content. For atomic points (theme, fields) it substitutes the default when the point is company-set or the partner value is absent. Placeholders are substituted last, after escaping rules of the renderer apply to the result.

For Struktur set by the company the block list of a mandatory page comes from the default template. Template blocks carry a stable `key`; blocks created from a template keep it. Partner values of editable points are taken from the draft block with the same `key`; blocks without match use template values. Free pages beyond the maximum are rendered offline. The resolver is used by the public read, the builder preview and the review view; snapshots keep storing partner values, so unlocking restores them.

*Alternative:* write defaults into every shop draft when settings change — destructive, needs a mass update and loses partner values; rejected.

### 4. Enforcement through the diff

Draft saves compute `ShopDiff` between stored and incoming draft; any entry whose point is company-set rejects the whole save. In locked-structure mode the server materialises missing template blocks (by `key`) into the draft so partner edits have a target. The same `ShopPermissionPolicy` implementation feeds the review requirement (`REVIEW` → submission, `FREE` → direct, unassigned → submission).

### 5. Builder adaptation

The builder loads `editable` (points and per-block-type field lists) with the shop. Components render only permitted controls: palette and toolbar (Struktur), properties fields, in-place `contenteditable` only for permitted text fields, design tab sections, page manager actions, template picker and setup dialog. One shared `hasHidden` flag drives the hint sentence. „Mein Webshop“ hides „Shop bearbeiten“ if no point is editable and keeps the submit/publish action there.

### 6. Settings page

Section „Anpassungen durch Partner“ above the reminders: preset radio (derived state), table with switch, checkbox and default input per point, column switch. Save shows „Betrifft N Shops“ (enabled shops) and runs the contrast rule of the design assistant on the default colours server-side; it increments `ShopSettings.revision` used by the review hint.

## Risks / Trade-offs

- [Resolver complexity for locked structure] → Limited to mandatory pages with template keys; covered by tests switching Advanced → Basic → Advanced with partner edits in between.
- [Partner texts written for the partner's own structure do not reappear in a locked template structure] → Expected and explained by „Weitere Gestaltung legt Ihr Unternehmen fest.“; values are kept for unlocking.
- [Immediate default change alters live shops without review] → Company is the author; confirmation with shop count; contrast check.
- [Mixed locks (free primary colour, locked text colour) can still produce contrast problems] → The design assistant evaluates the effective theme; findings caused only by company-set values are shown as Tipp to the partner and never block, since the partner cannot fix them.
- [Frontend and backend disagree on editable fields] → Server sends the list; server enforcement is authoritative.

## Migration Plan

No data migration; companies without settings review every change. Seed: one demo company with Basic and one with Advanced, templates get stable block keys.

## Open Questions

None.
