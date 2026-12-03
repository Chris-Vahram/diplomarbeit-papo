## Context

See proposal.md – Why. Current state: `Product` stores `price` (gross, AT) and `taxRatePercent` (20/13/10/0, `ArticleTax`), an optional `articleCategory` reference and no visible number. `OrderItem` snapshots `unitPriceSnapshot` (gross) and `taxRatePercentSnapshot`; `Order.applyTotalsFromItems` derives net from gross (`ArticleTax.totals`); commission uses `Order.netValue`. Portal orders and shop orders share one order-creation core. The portal order form and the shop cart compute totals client-side with `frontend/src/lib/price.js` (`cartTotals`, integer cents via `money.js`). Schema is Hibernate `update` without Flyway in demo/prod; dev/test use drop-and-create. New columns are added nullable and filled by idempotent startup migration services called from `DemoDataSeeder.onStart` (pattern: `ArticleTaxMigrationService`, which also calls `applyTotalsFromItems` for orders without totals). The VM holds demo data of two companies only. No BMD sample file exists.

Decisions confirmed by Chris on 04.12.2026: net price is the master value, orders use zone AT for now, Fachbereich is a company-managed catalog. Plan revised after a Codex adversarial review on 04.12.2026 (rounding, rollback, legacy orders, concurrency, placeholder numbers, import contract).

## Goals / Non-Goals

**Goals:** net-master pricing with two zones, visible article number, PP/QP/product group, Fachbereich catalog, snapshot per order item, identical totals in every view, import by article number, safe upgrade and rollback on populated PostgreSQL.

**Non-Goals:** zone selection per order, PP/QP shown to partners, commission on PP, any field from §5.1 beyond the listed ones, article export, BMD connector, update/upsert import.

## Decisions

### D1 Net master with four decimals, gross kept as derived column
`Product` gets `netPriceAt` (`numeric(12,4)`, master), keeps `taxRatePercent` as the AT rate, and gets optional `netPriceDe` (`numeric(12,4)`) + `taxRateDe`. The existing `price` column stays and always holds `ArticleTax.grossFromNet(netPriceAt, taxRatePercent)` (HALF_UP to cents); one helper sets it for form saves, import and migration. Four decimals make every two-decimal gross price reproducible: `round4(g / (1+r))` back-converts to exactly `g` because the error (≤ 0.00005 × 1.2) stays far below half a cent. So migration and gross import never move a selling price, and net values from BMD (cents) are stored unchanged.
*Alternatives:* net in cents — migration and gross import shift prices by a cent (review finding); drop `price` and compute gross everywhere — touches shop, cart and DTOs for no behavior gain.

### D2 One totals rule everywhere, legacy lines untouched
`ArticleTax.Line` carries gross unit, quantity, rate and an optional net unit. Totals: gross = Σ gross × qty; net = round2(Σ net × qty); USt = gross − net; per rate the same within the rate group. A line without net (legacy order item) uses today's derivation (`exactNet(gross × qty)`), so old orders, receipts and details keep their figures. Backend DTOs (`ProductDto`, enablement DTO, `PublicArticleDto`) expose the stored four-decimal net; `price.js` `cartTotals` and the shop cart compute net in integer ten-thousandths of a euro, then round once to cents, mirroring the backend. `OrderItemDto` and `ShopOrderConfirmationDto` build their tax lines from the same `ArticleTax.totals`.
*Alternative:* tax = Σ net × rate — cart and order could differ by a cent.

### D3 Zone AT for every order
The order core always snapshots the AT values. DE values live on the article only until the end customer has a country (Tobias, 2T). Recorded as deviation A-04 in `Abweichungen_Pflichtenheft.md`.

### D4 Article number and per-company serialization
New `articleNumber` (length 30) and `articleNumberNormalized` (`toUpperCase(Locale.ROOT)`) with DB unique constraint `(company_id, article_number_normalized)`. Canonicalization in one static helper used by product service and import: trim, pattern `[A-Za-z0-9./-]{1,30}`, reserved prefix `PAPO-` (case-insensitive) rejected for user input. Every write that sets or changes a number (product create/update, import commit) first takes `PESSIMISTIC_WRITE` on the company's `CompanyProfile` row, then checks existence, then writes — so manual saves and imports of one company are serialized and the second one sees the first one's numbers. A `ConstraintViolationException` on that constraint is still translated: manual save → 409 with the duplicate message; import commit → whole transaction rolled back, one retryable report error.
*Alternative:* rely only on the DB constraint — a late flush failure would roll back unrelated valid import rows without row feedback (review finding).

### D5 PP, QP, product group
`pp`, `qp` as `numeric(10,2)`, default 0, ≥ 0. `productGroup` as enum `A..E` stored as string. Company DTO includes them; partner, enablement and public shop DTOs do not (4T.1 decides partner visibility).

### D6 Fachbereich catalog
New entity `SpecialistArea` (table `specialist_areas`): company, code (≤ 10, upper case `Locale.ROOT`), name, normalized name, active; unique `(company_id, code)` and `(company_id, normalized_name)`. Resource `/api/company/specialist-areas` (list/create/update), service mirrors `CategoryService`: tenant-scoped lookup (foreign id = not found), `lockAreas` with `PESSIMISTIC_WRITE` on the referenced rows held until persistence for product writes and import commits, and deactivation taking the same row lock. `Product.specialistArea` nullable `@ManyToOne`. UI: second section on `company-category-list-page.js`. 4C will extend this entity.
*Alternative:* `kind` column on `Category` — the existing unique constraint `(company_id, normalized_name)` cannot be changed by Hibernate `update`.

### D7 Produktkategorie
The reference company's product categories are entered as normal article categories; nothing in code names them (public repository, multi-tenant product).

### D8 Import
`ProductImportDefinition` gets `articleNumber`, `netPriceDe`, `taxRateDe`, `pp`, `qp`, `productGroup`, `specialistArea` (code). Identity switches from normalized name to normalized article number (file duplicates, existing numbers, reserved prefix → row errors; create-only). The commit endpoint requires `priceType` (`NET` | `GROSS`), missing → 400; the import page preselects „Netto“. `GROSS` converts each zone with `round4(gross / (1+r))`. XLSX cells are read via `DataFormatter` as displayed text so "000123" stays. Commit order: lock company row (D4), lock referenced categories and Fachbereiche, re-validate rows against current state, persist, flush inside a try that maps a number conflict to the rollback report.

### D9 Migration and reconciliation
New `ArticleMasterMigrationService.migrate()` runs after `ArticleTaxMigrationService`, every startup, idempotent:
1. `netPriceAt = round4(price / (1 + rate/100))` where null (gross unchanged, D1).
2. Reconcile: for every article where `price ≠ grossFromNet(netPriceAt, taxRatePercent)`, set `netPriceAt` from `price` again and log the id (covers gross edits made by an older image after a rollback).
3. `articleNumber = 'PAPO-' || id` (full id, no padding), normalized likewise, `pp = qp = 0`, `productGroup = E` where null.
Order items are not backfilled; legacy items keep null net/PP/QP/group snapshots and the legacy totals path (D2), so `applyTotalsFromItems` never depends on new columns. `DemoDataSeeder` creates demo articles with explicit numbers (some with leading zeros), net prices, DE prices on some articles, PP/QP, groups and two generic Fachbereiche per company.

### D10 Upgrade and rollback rehearsal before merge
Dev/test profiles use drop-and-create, so tests alone do not prove the `update` path. Before merge, on a local PostgreSQL (docker compose) with the demo/prod schema strategy: (1) start the current `main` JAR with demo seed for two companies and place orders; (2) record article prices, order totals and commission records; (3) start the new JAR — check columns, both unique constraints, backfill, unchanged totals and commission; (4) restart — no changes, no errors; (5) start the `main` JAR again, edit one gross price; (6) start the new JAR — reconciliation corrects net, log shows the id. Same procedure as the tenancy release (three JARs).

## Risks / Trade-offs

- [Placeholder numbers in production] → reserved prefix cannot collide with BMD numbers; list marks them „vorläufig“; "Vor echten Daten" checklist gets the step "PAPO-Nummern durch BMD-Nummern ersetzen".
- [Unknown BMD number format] → single canonicalization helper; adjust when a sample arrives; import stays create-only.
- [Company-row lock serializes all article writes of one company] → article writes are rare company-admin actions; acceptable at ~100 partners.
- [Hibernate `update` adds the unique constraints on populated tables] → PostgreSQL allows multiple nulls; migration fills numbers before the first request; verified by D10.
- [Conflict with Tobias' 1T in the order core] → only `OrderItem` snapshots and totals change in the order core; merge order agreed in the task plan.

## Migration Plan

1. Pre-merge: rehearsal D10 passes.
2. Deploy: Hibernate adds nullable columns, `specialist_areas` and unique constraints; `ArticleMasterMigrationService` fills articles on startup.
3. Verify on the VM for both companies: every article has a number, net price and group; gross prices, order totals and commission list unchanged against the pre-deploy record.
4. Rollback: previous image ignores the new columns and keeps editing `price`; on the next deploy of this version step 2 of D9 reconciles those edits.
