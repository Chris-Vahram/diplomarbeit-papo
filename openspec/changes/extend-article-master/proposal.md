## Why

The reference company named the article master as one of its three priorities (feedback 03.11.2026, point 5; specification §5.1/§5.2). PAPO articles today have only a name, one gross price with an Austrian tax rate, an optional category and no visible article number, so PP/QP-based commission (4T.1), the training model (4C), the article export (3C) and a later BMD import have nothing to build on. Task 1C of the task plan.

## What Changes

- **BREAKING (price model):** the net price (four decimal places) becomes the master value. Each article stores a net price and tax rate for price zone AT (required) and optionally for price zone DE (DE rates 19, 7, 0 percent). The gross AT price is derived from net and kept for existing read paths; four decimals keep every existing gross price exact. Order totals stay derived from the gross price (USt never negative). This replaces the gross-master rule of `article-tax`.
- Visible article number (BMD article number): required, text, leading zeros and letters kept, unique per company, writes serialized per company. Existing articles get placeholder numbers `PAPO-<id>` (reserved prefix). Replaces the dormant change `add-unique-bmd-article-number`, which is removed in this change.
- PP (Provisionspunkte) and QP (Qualifikationspunkte) per piece, separate decimal fields, default 0.
- Product group A, B, C, D or E (E = article without PP/QP), required.
- Fachbereich: new company-managed catalog (code + name, activate/deactivate), optional reference on the article; no reference means "kein Fachbereich".
- Produktkategorie is the existing Artikelkategorie catalog; no new field.
- Order items snapshot net unit price, PP, QP and product group in addition to the existing gross price and tax rate. The net snapshot is history; order totals stay derived from the gross snapshot for old and new items.
- Orders always use price zone AT until the end customer has a country (Tobias' change 2T); zone selection is a later change.
- Article import: article number is the duplicate key (create-only, no silent update), new columns for all new fields, explicit net/gross price type (screen preselects net), concurrency-safe commit.
- Company article form and list show the new fields; partner article lists show the article number.
- Migration of existing (demo) articles with reconciliation after a rollback, upgrade/rollback rehearsal on PostgreSQL before merge; documented deviations in `Abweichungen_Pflichtenheft.md`.

Not in this change (own changes later): commission on PP and career levels (4T.1), training/ownership model (4C), Provisionsmodell, Einschulung erforderlich, Besitz qualifiziert, voucher/action flags, shop status with validity dates, serial numbers, maximum cart quantity, article sets, igL/reverse-charge tax matrix, price-zone selection per order, PP/QP display for partners, article export.

## Capabilities

### New Capabilities

- `specialist-areas`: company-managed Fachbereich catalog and its assignment to articles.

### Modified Capabilities

- `article-tax`: net price is the master value per price zone; gross derived; DE zone with its own rate set.
- `product-management`: article number, PP, QP, product group, Fachbereich and DE price zone as article fields with validation.
- `data-import`: article import identity by article number, new columns, net price default.
- `order-management`: order items snapshot net price, PP, QP and product group; order net value from net snapshots; zone AT; legacy items unchanged.
- `shop-checkout`: cart totals use the shared totals rule.

## Impact

- Backend: `Product`, `ProductRequest`/`ProductDto`, `ProductService`, `ArticleTax`, `OrderItem`, `Order` totals, `OrderService`/shop order core, import definition, demo seeder, new Fachbereich entity/resource/service, new idempotent migration service.
- Frontend: company article list and form, category management page (Fachbereich section), import page, partner article list.
- Docs: `CLAUDE.md` key decisions, `Documentation/Abweichungen_Pflichtenheft.md`, data model documentation.
- No new dependency. Existing orders, totals and commission records stay unchanged.
