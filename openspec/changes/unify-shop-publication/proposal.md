## Why

Today every shop page and the design are published separately. For the planned company review of partner shops (`add-shop-change-review`) and the restricted shop mode (`endkundenshop-basic-mode`) the company must always see and release one consistent overall state of a shop, never a mix of old and new pages that may no longer fit together. This change lays that foundation without adding new business rules: the whole shop becomes the unit of publication.

## What Changes

- **BREAKING** A shop has one shop draft (all designable pages incl. their menu name, URL segment, order, online flag, SEO fields, plus the design) and one live state. The partner publishes the whole shop with one action „Shop veröffentlichen“; per-page publish, per-page unpublish and „Design veröffentlichen“ are removed.
- The live state is an immutable shop snapshot. The previous live snapshot is kept; „Vorherigen Stand laden“ copies it into the draft instead of putting it live directly.
- Page metadata (menu name, URL segment, navigation order, online/offline of free pages, SEO) becomes part of the draft and takes effect only on publication.
- Page limits, the link-consistency rule and the design assistant's publish gating are evaluated over the whole shop draft at publication.
- Autosave and optimistic locking stay per page and per design; publication additionally checks one shop-draft version so no half-saved state is published.
- First-time setup („Shop einrichten“) sets only the draft.
- Image use and public delivery refer to draft and shop snapshots instead of page versions.
- Existing shop data are demo data and are replaced by a new seed; no data migration.
- „Mein Webshop“ shows whether the draft differs from the live shop.

## Capabilities

### New Capabilities

- `shop-publication`: Shop draft, immutable live and previous shop snapshots, whole-shop publication, loading the previous state into the draft, change indicator.

### Modified Capabilities

- `shop-pages`: Draft and published versions per page are replaced by the shop draft and shop snapshots; page limits and navigation refer to the snapshot.
- `shop-builder`: One publish action for the whole shop, page metadata as draft, restore via draft, link rule on the draft, shop-draft version check.
- `shop-theme`: The design is part of the shop draft and is no longer published separately.
- `shop-templates`: First-time setup writes only the draft.
- `shop-assets`: Image use and delivery refer to the shop draft and shop snapshots.
- `shop-design-assistant`: Publish gating evaluates the whole shop draft.

## Impact

- Backend `shop`: `ShopPage`, `ShopTheme` lose published/previous columns; new entity for shop snapshots; `ShopEditorService`, `PartnerShopPageResource`, `PartnerShopResource`, `ShopPageService`, `ShopAssetService`, `PublicShopResource`, `ShopPageBootstrap`, `DemoDataSeeder`.
- REST: `POST /api/partner/shop/publish` and `/restore` replace `/pages/{id}/publish|unpublish|restore` and `/theme/publish`.
- Frontend `shop-editor`: `shop-builder.js`, `design-panel.js`, `page-manager.js`, `page-thumbnails.js`; „Mein Webshop“ page.
- Tests for shop editor, public shop, assets and templates.
- Prerequisite for `add-shop-enablement`, `add-shop-change-review` and `endkundenshop-basic-mode`.
