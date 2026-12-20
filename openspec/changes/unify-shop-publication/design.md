## Context

Shop content today is versioned per page (`ShopPage.draftContent/publishedContent/previousPublishedContent`) and for the design (`ShopTheme.draftTheme/publishedTheme/previousPublishedTheme`). Page metadata (`segment`, `menuName`, `position`, `online`, SEO fields) is not versioned at all and is effective immediately. Publication, unpublication and restore exist per page and for the design.

The explore session of 19./20.12.2026 decided that a shop is always released and published as one consistent whole, because the planned company review (`add-shop-change-review`) must never put a half-finished mix online. This change only restructures publication; it introduces no review, enablement or permission rules. All existing shop data are demo data and may be replaced.

## Goals / Non-Goals

**Goals:**
- One shop draft and immutable shop snapshots (live, previous).
- One publication for the whole shop, incl. page metadata and design.
- Keep fine-grained autosave and optimistic locking so two tabs on different pages do not block each other.
- A snapshot model that `add-shop-change-review` can extend with a submitted snapshot without further restructuring.

**Non-Goals:**
- Company review, submission, rejection (→ `add-shop-change-review`).
- Partner enablement and new status values (→ `add-shop-enablement`).
- Permissions and presets (→ `endkundenshop-basic-mode`).
- Version history beyond one previous snapshot.
- Migration of existing shop data.

## Decisions

### 1. Draft stays in the existing rows, snapshots go into a new table

`ShopPage` keeps `draftContent` and all metadata columns (now meaning: draft metadata); `ShopTheme` keeps `draftTheme`. The published/previous columns are dropped. A new entity `ShopSnapshot` (shop, kind `LIVE|PREVIOUS`, JSON `content`, `createdAt`, `createdBy`) holds the whole shop:

```json
{ "theme": {...},
  "pages": [ { "pageId": 12, "kind": "MANDATORY", "slot": "HOME", "segment": "startseite",
               "menuName": "Startseite", "position": 0, "online": true,
               "seoTitle": null, "seoDescription": null, "blocks": [...] } ] }
```

At most one row per kind and shop (unique constraint). Publication runs in one transaction: delete PREVIOUS, LIVE → PREVIOUS, insert new LIVE.

*Alternatives:* (a) a third version column per page plus a shop-level pointer — keeps the per-page model and makes a consistent shop state hard to guarantee; (b) one fully versioned table for drafts too — would turn every autosave into a snapshot write and break per-page locking. A JSON snapshot matches the existing JSON block storage and keeps the public read to one row.

`add-shop-change-review` adds the kind `SUBMITTED` to the same table.

### 2. Page identity in snapshots

Snapshots reference pages by `pageId`. A free page deleted in the draft remains in the live snapshot until the next publication; the public read never joins back to `ShopPage` for content, only the snapshot is used. The public URL lookup resolves the segment inside the live snapshot.

### 3. Shop-draft version

`PartnerShop` gets a `draftRevision` counter, incremented in the same transaction as every draft save (page content, page metadata, page create/delete/reorder, theme). The builder reads it with the shop and sends it with publication; a mismatch is refused. Per-page `@Version` stays for autosave conflicts. Reorder stays excluded from the page optimistic lock but increments `draftRevision`.

### 4. Validation at publication

Publication validates the assembled draft as a whole: page limits, unique segments, link consistency (every `buttonPage` points to a page online in the draft), block schema, and the design assistant's blocker rules server-side. Warnings are returned for confirmation by the client as today, now grouped by page. Pages marked offline in the draft are not public; they only need a well-formed draft (lenient schema), so an unfinished offline page never blocks publishing the rest of the shop. Strict checks apply as soon as the page is marked online.

### 5. Change indicator

„Unveröffentlichte Änderungen“ is computed by comparing the assembled draft JSON with the live snapshot after normalisation (stable key order). No stored flag, so it cannot drift.

### 6. Seed and template bootstrap

`ShopPageBootstrap` creates the draft pages from the default templates and immediately writes the first LIVE snapshot, so every shop has a live state from the start (needed for the public read and for the later diff in the review). `DemoDataSeeder` is adapted; demo databases are recreated.

## Risks / Trade-offs

- [Large builder UI change: publish buttons, page status labels and the design tab lose their per-item states] → One shared publish bar component; page miniatures show draft state only.
- [Snapshot JSON grows with pages × blocks] → At most 20 pages with validated, length-limited fields; well below 1 MB per snapshot.
- [Deleted page still referenced by live snapshot while its `ShopPage` row is gone] → Snapshot is self-contained; asset usage scan reads snapshots, not rows.
- [Partner used to publish small fixes per page now publishes everything] → Change indicator plus the warning dialog listing what is contained; the change list itself follows in `add-shop-change-review`.

## Migration Plan

No data migration. Hibernate `update` on demo/prod drops nothing automatically, and the old `shop_theme.publishedTheme` is NOT NULL. A startup step (`ShopPublicationMigrationService`, called by `ShopPageBootstrap`) therefore resets the shops while a legacy published column exists: it deletes all snapshots, pages and designs, clears the setup mark, drops the legacy columns, and the bootstrap recreates the defaults with a first live state from them, so no old unpublished draft goes live (demo data only, confirmed 20.12.2026). Shops, releases, images, inquiries and statistics stay. It runs once; afterwards the columns are gone. Rollback = previous image plus database backup from the nightly job.

## Open Questions

None.
