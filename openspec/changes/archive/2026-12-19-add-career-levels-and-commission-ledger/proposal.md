## Why

The company's test feedback (03.11.2026, point 8) and its specification (§6, §10, BR-01–04, BR-09–11, BR-22) show that one commission percentage per partner on the net order value does not match its model: commission is calculated on PP with a rate that depends on the partner's career level and the article's commission model, QP decide the career level, all values stay provisional until settlement, values move positively and negatively, and unpaid bonus shares go to a company bonus pool. The company asked mainly that the data model reflects these distinctions now (task 4T.1, Tobias).

## What Changes

- **Career levels:** the company defines any number of levels per company (rank, name, QP threshold). The lowest level has threshold 0. Each partner has exactly one current level; every level change is recorded with time, cause and actor.
- **Commission models:** company-managed catalog (e.g. VITALSTOFF, PHYSIOTRON), separate from the article category (§5.1). An article references at most one model; without a model it earns no commission.
- **Rates:** per level × commission model a sales rate in percent and a training-bonus rate in percent. The training-bonus rate is stored only; no bonus is booked in this change.
- **Commission ledger („Provisionsbewegungen“):** append-only bookings with PP, QP, rate, amount, kind, status, reason, actor and an optional reference to a reversed booking. Bookings are never overwritten.
  - Every new order (portal and shop) books one sales movement per order line: PP × quantity × rate of the partner's current level for the article's model.
  - The company books manual corrections (positive or negative PP, QP and/or amount) with a mandatory reason.
  - Every movement has status `VORLAEUFIG`; the status `ABGERECHNET` exists in the model but is set only by a later settlement change (B-07).
- **Automatic promotion:** QP from movements of fulfilled orders plus corrections are summed over the whole time; when the sum reaches a higher threshold the partner rises automatically. Demotion only manually by the company with a reason. These rules are assumptions (A-14 K1–K3) until the company answers.
- **Order snapshot for 4C.2:** every new order line additionally stores the article's commission model, Fachbereich and „Einschulung erforderlich“ (yes/no/open) at ordering time, so the instruction process reads order-time facts instead of today's catalog.
- **Instruction case without eligible person:** the company can close an open instruction case with the final status `KEINE_BERECHTIGTE_PERSON` and a reason; the case hands off once without recipient. This is the trigger the bonus pool needs later (A-13); the pool booking itself follows with the training-bonus integration.
- **Bonus pool:** one pool account per company, visible to the company only. The company books inflows, uses and corrections manually with a reason; history and balance are shown. Automatic inflows from the training bonus follow after 4C.2.
- **Partner view:** articles and cart show PP, QP and the expected commission; the dashboard shows current level, progress to the next level, provisional PP/QP/commission for the selected period and the mandatory notice „Vorläufige Werte: …“ (§10.3).
- **BREAKING:** `Partner.commissionPercent` is removed from form, API, import and export; the 5/10/15 preset disappears. Existing commission records stay unchanged as legacy data and are never recalculated.
- Documentation: replace the locked decision „Provision = `Partner.commissionPercent`, keine CommissionLevel-Entität“ in `CLAUDE.md`, backlog B-03 and the decisions log; deviations A-13/A-14 updated.

Not in this change: training bonus bookings and automatic pool inflows (after 4C.2), negative bookings from cancellation/return (5T.2), payment date, settlement run and payout (B-07), future-dated rule versions, own-purchase discount and PHYSIOTRON threshold (4T.2), employee team commissions (B-09).

## Capabilities

### New Capabilities

- `career-levels`: company-defined levels with QP thresholds, rates per level × commission model, partner level, automatic promotion, manual change and level history.
- `commission-models`: company catalog of commission models and the article reference.
- `commission-ledger`: append-only commission movements from orders and manual corrections, provisional status, company and partner views.
- `bonus-pool`: company pool account with manual bookings, history and balance.

### Modified Capabilities

- `commission`: per-order calculation moves from percentage × net value to PP-based movements; the partner percentage is removed.
- `partner-management`: career level instead of commission percentage; five-percent preset removed.
- `product-management`: partner sees PP and QP of enabled articles.
- `partner-order-cart`: commission preview from PP and rates.
- `partner-dashboard`: level, progress and provisional values with mandatory notice.
- `data-import`: partner import without commission percentage.
- `data-export`: order, commission and partner exports follow the new model.
- `order-management`: order items snapshot commission model, Fachbereich and „Einschulung erforderlich“.
- `customer-instruction` (from `add-customer-instruction-process`, not yet archived): final status „Keine berechtigte Person“.

## Impact

- Backend: new entities `CareerLevel`, `CommissionModel`, `CareerLevelRate`, `PartnerLevelChange`, `CommissionMovement`; `Product.commissionModel`, `Partner.careerLevel`; `CommissionService` books movements; `OrderService`, `DashboardService`, `CsvExportService`, `MasterDataExport`, `PartnerImportDefinition`, `DemoDataSeeder`; `OrderItem` snapshot columns; `CustomerInstruction` status and close operation (Chris' package, coordinated); startup migration for existing companies and partners.
- API: new company resources for levels, rates, models, movements, corrections and pool; partner endpoints for own level and movements; `commissionPercent` removed from partner DTOs/requests.
- Frontend: company pages „Karrierestufen“ and „Provision“ (movements, pool), article form field, partner form level select, partner catalogue/cart/dashboard.
- Schema: five new tables, two nullable foreign keys; `partner.commission_percent` stays and is written as 0 for new partners.
- Release: after deployment new orders earn 0 until the company has entered models and rates; legacy orders keep their stored commission.
