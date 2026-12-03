## Context

See proposal.md – Why. Current state: `Product` stores `price` (gross, AT) and `taxRatePercent` (20/13/10/0, `ArticleTax`), an optional `articleCategory` reference and no visible number. `OrderItem` snapshots `unitPriceSnapshot` (gross) and `taxRatePercentSnapshot`; `Order.applyTotalsFromItems` derives net from gross; commission uses `Order.netValue`. Portal orders and shop orders share one order-creation core. Schema is Hibernate `update` without Flyway; new columns are added nullable and filled by idempotent startup migration services called from `DemoDataSeeder.onStart` (pattern: `ArticleTaxMigrationService`). The VM holds demo data of two companies only. No BMD sample file exists.

Decisions confirmed by Chris on 04.12.2026: net price is the master value, orders use zone AT for now, Fachbereich is a company-managed catalog.

## Goals / Non-Goals

**Goals:** net-master pricing with two zones, visible article number, PP/QP/product group, Fachbereich catalog, snapshot per order item, import by article number, safe migration of demo data.

**Non-Goals:** zone selection per order, PP/QP shown to partners, commission on PP, any field from §5.1 beyond the listed ones, article export, BMD connector, update/upsert import.

## Decisions

### D1 Net master, gross kept as derived column
`Product` gets `netPriceAt` (master), keeps `taxRatePercent` as the AT rate, and gets optional `netPriceDe` + `taxRateDe`. The existing `price` column stays and always holds `ArticleTax.grossFromNet(netPriceAt, taxRatePercent)`; it is set in exactly one place (`ProductService.applyRequest`, import commit and migration all call the same helper). Shop, cart, order-form and dashboard code that reads `price` as gross stays unchanged.
*Alternative:* drop `price` and compute gross everywhere — touches shop, cart, DTOs and frontend for no behavior gain.

### D2 Order totals from snapshots
`OrderItem` gets `unitNetSnapshot`, `ppSnapshot`, `qpSnapshot`, `productGroupSnapshot`. `unitPriceSnapshot` stays the gross unit price. `ArticleTax.totals` takes net and gross per line: gross total = Σ gross × qty (matches what partner and shop cart show), net total = Σ net × qty, tax = gross − net. Commission keeps using `Order.netValue`, now an exact sum of net snapshots.
*Alternative:* tax = Σ net × rate, gross = net + tax — totals could differ by a cent from the cart sum the user saw.

### D3 Zone AT for every order
The order core always snapshots the AT values. DE values live on the article only until the end customer has a country (Tobias, 2T). Recorded as deviation A-04 in `Abweichungen_Pflichtenheft.md`.

### D4 Article number
New `articleNumber` (text, length 30) and `articleNumberNormalized` (upper case) with DB unique constraint `(company_id, article_number_normalized)` as race guard; service checks first for the German message. Canonicalization: trim; pattern `[A-Za-z0-9./-]{1,30}`; case and leading zeros kept in `articleNumber`. One shared static helper is used by the product service and the import definition. Without a BMD sample this is an assumption; the pattern is the single place to adjust.
*Alternative:* numeric column — loses leading zeros; rejected.

### D5 PP, QP, product group
`pp`, `qp` as `BigDecimal(10,2)`, default 0, ≥ 0. `productGroup` as enum `A..E` stored as string. Company DTO includes them; the partner/enablement DTO does not (4T.1 decides partner visibility).

### D6 Fachbereich catalog
New entity `SpecialistArea` (table `specialist_areas`): company, code (≤ 10, upper case), name, active; unique `(company_id, code)` and `(company_id, normalized_name)`. Resource `/api/company/specialist-areas` (list/create/update), service mirrors `CategoryService` (tenant scoping, lock on assignment, inactive rejected for new assignment). `Product.specialistArea` nullable `@ManyToOne`. UI: second section on `company-category-list-page.js`. 4C will extend this entity.
*Alternative:* `kind` column on `Category` — the existing unique constraint `(company_id, normalized_name)` cannot be changed by Hibernate `update`; a separate small table is simpler and safer.

### D7 Produktkategorie
The reference company's five product categories are entered as normal article categories; nothing in code names them (public repository, multi-tenant product).

### D8 Import
`ProductImportDefinition` gets fields `articleNumber`, `netPriceDe`, `taxRateDe`, `pp`, `qp`, `productGroup`, `specialistArea` (code). Identity switches from normalized name to normalized article number (file duplicates and existing numbers rejected per row, create-only). The price-type toggle keeps both options, default becomes `NET`; `GROSS` converts each zone to net with the zone's rate (`ArticleTax.net`). XLSX cells are read as formatted text so "000123" stays.

### D9 Migration
New `ArticleMasterMigrationService.migrate()` after `ArticleTaxMigrationService`, idempotent (only fills nulls):
1. `netPriceAt = ArticleTax.net(price, taxRatePercent)` where null; then `price = grossFromNet(...)` for those rows.
2. `articleNumber = lpad(id, 6, '0')`, normalized likewise, `pp = qp = 0`, `productGroup = E` where null.
3. `OrderItem.unitNetSnapshot = ArticleTax.net(unitPriceSnapshot, taxRatePercentSnapshot)` where null. Order totals and commission records are not recalculated; pp/qp/group snapshots stay null for old items.
`DemoDataSeeder` creates demo articles with explicit numbers, net prices, some DE prices, PP/QP, groups and two generic Fachbereiche.

## Risks / Trade-offs

- [Gross of migrated articles moves by up to 1 cent] → only demo data on the VM; spec scenario documents it; old orders keep their snapshots.
- [Unknown BMD number format] → single canonicalization helper and pattern; adjust when a sample arrives; import stays create-only.
- [Hibernate `update` adds the unique constraint on a table with null numbers] → PostgreSQL allows multiple nulls; migration fills all rows in the same startup before any user request.
- [Conflict with Tobias' 1T in the order core] → only `OrderItem`/totals change in the order core; merge order agreed in the task plan.
- [Partner-facing `price` semantics unchanged] → gross still exact per piece; net shown below derived from the stored net.

## Migration Plan

1. Deploy: Hibernate adds nullable columns, `specialist_areas` table and unique constraints; `ArticleMasterMigrationService` fills articles and order items on startup.
2. Verify on the VM: every article has a number, net price, group; existing order totals and commission list unchanged (compare before/after for both companies).
3. Rollback: previous image ignores the new columns; `price` stays valid gross. The 1-cent gross changes of migrated demo articles are not reverted.
