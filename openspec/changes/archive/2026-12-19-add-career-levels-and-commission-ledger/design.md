## Context

Today `CommissionService.createForOrder` stores one `CommissionRecord` per order (`@OneToOne`, unique `order_id`) with `netValue × Partner.commissionPercent`. Dashboards, order lists, mails and the CSV exports read that record. Since `extend-article-master` every article has PP and QP, and every `OrderItem` snapshots PP, QP and product group. Order status is `SUBMITTED → REVIEWED → FULFILLED`; there is no cancellation, return or payment date. Every company-owned row belongs to one `CompanyProfile`; company catalogs (category, Fachbereich) follow the pattern of `SpecialistArea`.

Company rules (Pflichtenheft §6, §10, BR-01–04, BR-09–11, BR-22) and open questions (deviations A-13, A-14) are the input. Concrete rates and the company name stay out of the public repository; they are entered as data.

## Goals / Non-Goals

**Goals:** configurable levels and rates without hard-coded values; PP-based commission per order line; append-only ledger that already carries kind, status and correction reference so later changes (4C.2 bonus, 5T.2 cancellation, B-07 settlement) only add bookings; partner sees level, points and provisional values; company pool account.

**Non-Goals:** training bonus bookings, automatic pool inflows, cancellation/return bookings, payment date, settlement run, payout, future-dated rule versions, own-purchase discount, team or employee distribution (B-09), the old B-03 percentage level-up.

## Decisions

### D1 Commission model is a company catalog, not an enum
`CommissionModel(id, company, code, name, active)`, unique `(company, code)`. §5.1 says „VITALSTOFF, PHYSIOTRON, KEINES oder zukünftig weitere; konfigurierbar“. „KEINES“ is not a row: `Product.commissionModel = null` means no commission. Alternatives: enum (hard-coded, breaks multi-company neutrality), product group A–E (the specification names a separate field). Same CRUD/deactivation rules as `SpecialistArea`: an inactive model cannot be newly assigned; existing assignments keep working.

### D2 Levels and rates
`CareerLevel(id, company, rank, name, qpThreshold)`, unique `(company, rank)` and `(company, lower(name))`. Rank 1 is the lowest and always has threshold 0; thresholds strictly increase with rank. `CareerLevelRate(id, level, commissionModel, salesPercent, trainingBonusPercent)`, unique `(level, model)`, percent 0–100 with two decimals. A missing rate row means 0 percent for that combination. A level can be deleted only when no partner holds it and it is not rank 1; movements keep a name snapshot, so deletion does not break history.

### D3 Rule history = snapshot on every movement, changes apply to new bookings only
BR-04 asks for configurable and time-versionable rules. Every movement stores the level name, model code and percentage used, so a later rate change never alters past values (BR-09, §5.2). Rates and levels carry `updatedAt/updatedBy`. Future-dated validity („gilt ab 1.3.“) is left out: the company changes the value on the day it should apply. Alternative: versioned rule sets with `validFrom` — more tables and UI for a case nobody has asked for yet; recorded as deviation in A-14.

### D4 Ledger table
`CommissionMovement(id, company, account, partner?, order?, orderItem?, kind, pp, qp, ratePercent?, amount, levelName?, modelCode?, status, reason?, reverses?, createdAt, createdBy)`.
- `account` ∈ `PARTNER`, `POOL`; `partner` set iff `PARTNER`.
- `kind` ∈ `SALE`, `CORRECTION`, `POOL_IN`, `POOL_USE`; `TRAINING_BONUS` and `RETURN`/`CANCELLATION` are added by later changes.
- `pp`, `qp`, `amount` are signed (scale 2). `status` ∈ `VORLAEUFIG`, `ABGERECHNET`; only `VORLAEUFIG` is written now.
- No update or delete endpoint. A wrong booking is fixed by a correction that references it (`reverses`).
Alternative: keep `CommissionRecord` and add columns — its unique `order_id` would survive Hibernate `update` and block more than one row per order.

### D5 Booking an order
In `OrderService.createOrder` (portal, company manual and shop path share it) after items are stored: for each item one `SALE` movement with `pp = ppSnapshot × quantity`, `qp = qpSnapshot × quantity`, `ratePercent` from the partner's current level × the article's model (0 without model or without rate), `amount = pp × rate / 100` rounded HALF_UP to cents per line. The model code is stored on the movement (`modelCode`) and on the order line (D12). Same transaction as the order, so the duplicate-submit guard still yields exactly one set of movements. The order's commission = sum of its `PARTNER` movements; `OrderDto.commissionPercentUsed` is null for new orders (mixed rates), the UI shows the amount only.

### D6 Legacy records
`CommissionRecord` stays read-only. Reads (order list, dashboard, exports) use movements if an order has any, otherwise the legacy record. No conversion: the legacy basis is net value × percent and cannot be expressed in PP.

### D7 Level computation (assumptions A-14 K1–K3)
`qualifyingQp(partner) = Σ qp of PARTNER movements where order is null or order.status = FULFILLED`. Evaluated after an order becomes `FULFILLED` and after each correction. If a higher level's threshold ≤ sum, the partner moves to the highest such level (`PartnerLevelChange` cause `AUTO`, actor system). Never automatically down. The company sets any level manually with a mandatory reason (cause `MANUAL`). Every history entry stores the qualifying QP at that moment; after a manual change only thresholds above that value promote again (review 19.12.2026), so a manual demotion holds. A new level applies to bookings created afterwards (K4). Partner row is locked (pessimistic write) during evaluation and level change, as in other partner writes.

### D8 Corrections and pool
Company endpoint books a `CORRECTION` on a partner (any of PP, QP, amount non-zero; reason 3–500 chars; optional `reverses` id of the same company). Pool endpoint books `POOL_IN`/`POOL_USE` (amount > 0, sign set by kind; reason required). Pool balance = Σ amount of `POOL` movements; it may become negative only through corrections (A-13 P7 open), uses are rejected if they exceed the balance. The pool is company-only; no partner endpoint exposes it.

### D9 Partner visibility
Enabled-article responses gain `pp`, `qp` and `expectedRatePercent` (partner's current level × model). The public shop catalogue stays without points. Cart preview = Σ round(pp × qty × rate / 100) per line in integer cents, identical to D5. Partner endpoints: `GET /api/partner/career` (level, QP sum, next level and missing QP) and `GET /api/partner/commission-movements?from&to` (own movements only, without `createdBy`).

### D10 Dashboard
New partner card „Punkte und Provision“: level, progress, Σ PP, Σ QP and Σ amount of own movements created in the selected period, with the fixed notice „Vorläufige Werte: PP, QP und Provisionen können sich bis zur endgültigen Provisionsabrechnung durch Rücktritte, Retouren, Stornos und Korrekturen verändern.“ Existing cards keep their fulfilled-only convention; their commission per order now comes from D6.

### D11 Removing the partner percentage
`Partner.commissionPercent` leaves DTOs, requests, form, import and export. The entity keeps the field internally and writes 0 for new partners, so the NOT NULL column stays valid and an old image can still start (rollback). New partners get the rank-1 level of their company with a history entry (cause `START`); the level cannot be chosen on create (review 19.12.2026), the partner form shows it read-only and later changes go through the level dialog with reason. Partner import no longer maps a commission column; imported partners get rank 1 with the same history entry. A company without levels (provisioned at runtime) gets „Stufe 1“ on demand under the company row lock.

### D12 Order-time facts for the instruction process
`OrderItem` gains `commissionModelCode` (text snapshot), `specialistArea` (FK, nullable) and `requiresInstructionSnapshot` (Boolean, null = open), set in `OrderItem.from(product)` next to PP/QP. Answer to Chris' question 1 (`Prueffaelle_Einschulung.md`): the order line is the producer, the event is order creation inside `createOrder`; 4C.2 reads the stored line, never the current article. The movement keeps its own `modelCode` so the ledger stays readable without joins. Legacy lines stay null (no backfill from today's catalog). Set components and applied own-purchase discount are not part of this change (Q8, 4T.2).

### D13 Final status `KEINE_BERECHTIGTE_PERSON`
`CustomerInstruction.Status` gains `KEINE_BERECHTIGTE_PERSON`, plus `closedAt`, `closedBy`, `closeReason`. A company operation `close(companyId, caseId, expectedRevision, reason, actor)` follows the locking and revision pattern of `replace`. Allowed from `ZUTEILUNG_ERFORDERLICH` and `ZUGETEILT`; after `NACHWEIS_VORHANDEN` → 409 (corrections after confirmation stay open, P3). The handoff record gets a nullable performing partner and an outcome (`DURCHGEFUEHRT`, `KEINE_BERECHTIGTE_PERSON`) so one consumer handles both. Alternative: a pool-specific flag on the movement — rejected, the decision belongs to the instruction case and must be traceable there. No pool booking yet: the amount needs the training-bonus rate, and which level's rate applies without recipient is open (BP8). Code lives in Chris' `training` package; implemented in coordination with him (task 0.1).

## Risks / Trade-offs

- [Commission 0 after deployment until the company enters models and rates] → migration creates no rates on purpose (no invented values); company dashboard shows „Provisionssätze fehlen“ while any active model has no rate on any level; demo seeder fills demo data.
- [Promotion based on assumed rules] → isolated in one service method; manual override exists; assumptions listed in A-14.
- [Rounding per line vs. per order differs by cents] → per line, documented and identical in preview and booking.
- [Ledger grows with lines] → ~100 partners; indexes on `(company, partner, createdAt)` and `order_id`.
- [Two commission sources during transition] → one read helper (D6) used everywhere; tests for legacy and new orders.

## Migration Plan

Startup migration (idempotent, like `CompanyTenancyMigrationService`): per company without levels create rank 1 „Stufe 1“, threshold 0; set every partner without level to it with a `PartnerLevelChange` (cause `MIGRATION`). No movements for existing orders. A second startup step rebuilds the CHECK constraint `customer_instruction_status_check` from the enum, because schema strategy `update` keeps the old value list and would reject `KEINE_BERECHTIGTE_PERSON` (review 19.12.2026). Rehearsal main JAR ↔ new JAR on local PostgreSQL before merge. Rollback: the old image ignores the new tables and columns; partners created in between have `commission_percent` 0 and earn no commission under the old image until edited.

## Open Questions

Company answers may change D7, D8 and D3 before or after implementation (A-13 BP1–BP7, A-14 K1–K7, in `Documentation/Fragen_an_die_Firma.md`). Most relevant: K1–K3 (QP period, demotion, provisional QP), K4 (when a new rate applies), BP7 (negative pool balance).
