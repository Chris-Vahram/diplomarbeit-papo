## 0. Before implementation

- [x] 0.1 Tobias reviews proposal, design and specs; Chris confirms D9 (`ownDiscountPercent > 0` as 4C.2 exclusion signal). Record decisions here.
  - 19.12.2026: Tobias approved proposal, design and specs. D9 is implemented as an assumption; Chris' confirmation is still open (no code depends on it beyond the stored line value).

## 1. Data model and migration (backend)

- [x] 1.1 `KundeOrigin.SELF`, `Order.purpose` (`CUSTOMER`/`OWN`), `OrderItem.ownDiscountPercent` and `undiscountedNetSnapshot`, `CareerLevelRate.ownDiscountPercent`, `CommissionModel.ownDiscountThresholdPp`, `Partner.ownPurchaseStartPp`, entity `PartnerOwnPurchaseStartChange`.
- [x] 1.2 `OwnCustomerService.sync(partner)` (D2) called from company create/update, partner self-edit and import; tests per write path incl. Firma/Privat derivation.
- [x] 1.3 Startup migration: `purpose = CUSTOMER` where null, one synced `SELF` Kunde per partner, idempotent; test on second start.
- [x] 1.4 Exclude `SELF` from DOI jobs (reminder, expiry, deletion), dormancy marker, Kunde validation and the confirmed-portal-customer export selection; tests.

## 2. Rates, threshold and start value (backend)

- [x] 2.1 Rate matrix request/DTO with optional own-discount rate (0–100, null = follow); model request/DTO with threshold (≥ 0, null = none); tests for range, reset, follow behaviour.
- [x] 2.2 Company endpoint for the PP start value with mandatory reason and history; partner read endpoint with start value, cumulative PP and remaining PP per threshold model; tests for reason, history, tenant isolation, partner write denied.
- [x] 2.3 `OwnPurchaseService.cumulativePp` (D7) and rate resolution (D4); tests for fulfilled-only, customer orders ignored, threshold not reached, order reaching the threshold, article without model.

## 3. Order flow (backend)

- [x] 3.1 `createForPartner` for `SELF` (D5): master-data completeness check (409), skip DOI and legal confirmation, `purpose = OWN`; company manual order and shop reject `SELF` (400); tests.
- [x] 3.2 Line discount (D6): discounted net half up four decimals, gross derived, undiscounted net kept, rates frozen; tests incl. DE zone, later rate change, customer lines without discount.
- [x] 3.3 `CommissionService.bookOrder` rate 0 / amount 0 for `OWN` lines with PP/QP unchanged (D8); QP promote on fulfilment; tests.
- [x] 3.4 Mails (D10): only partner mail with badge and discount for order and shipping; tests for the outbox.
  - The company order notice stays (marked „Neue Eigenbestellung“): the company processes the order. Only the customer mails are dropped.
- [x] 3.5 Order DTOs with purpose and discount fields; purpose filter in partner and company order lists; tests.
- [x] 3.6 Partner dashboard: revenue/count/commission exclude `OWN`, separate „Eigenbestellungen“ figure, threshold progress; tests.
- [x] 3.7 CSV order export columns „Art“ and „Eigenrabatt“; customer export origin „Eigenbedarf“; company Kunde edit on `SELF` rejected (409); tests.
  - Customer workbook gains a last column „Herkunft“ (Portal/Eigenbedarf); own customers are selectable for export with an empty DOI status.
- [x] 3.8 Demo seeder: own-discount override in one cell, PHYSIOTRON-like threshold, one start value, one fulfilled own order (dev/demo only).

## 4. Frontend

- [x] 4.1 Rate matrix: own-discount input per cell with „wie Verkauf (x %)“ placeholder and reset; model form: „Eigenrabatt ab kumulierten PP“.
- [x] 4.2 Partner detail (company): PP start value with reason and history.
- [x] 4.3 „Meine Endkunden“: pinned „Eigenbedarf“ row, no edit/delete, „Für mich bestellen“, „Stammdaten ergänzen“ hint.
- [x] 4.4 Order wizard: own order without confirmation step; discount rate and discounted price in cart and review; notices for discount and missing threshold PP; master-data block message.
- [x] 4.5 Badge „Eigenbestellung“ and purpose filter in partner and company order lists, details, confirmation and print document with discount per line.
- [x] 4.6 Partner dashboard: „Eigenbestellungen“ figure and threshold progress; company end-customer list: „Eigenbedarf“ label, filter, no edit.

## 5. Documentation and verification

- [x] 5.1 Deviation A-15 in `Documentation/Abweichungen_Pflichtenheft.md` (fulfilled instead of paid, no reduction by withdrawals, rounding, QP of own orders, no commission on undiscounted own orders); questions in `Documentation/Fragen_an_die_Firma.md`; update 4T.2 status in `Specification/AUFGABENPLAN_2026-12.md`.
- [x] 5.2 Full backend test suite (`-Dquarkus.http.test-port=8091`), JavaScript syntax check, `git diff --check`, `openspec validate partner-internal-order --strict`.
- [x] 5.3 Manual check in the browser: own order with discount, below threshold, missing master data, company views and export.

## 6. Scope extension: own order by the company (19.12.2026, Tobias)

- [x] 6.1 Update proposal, design (D5, D11) and specs: the company may enter own orders on the partner's behalf; shop stays excluded.
- [x] 6.2 Backend: drop the partner-only check, actor-dependent master-data message, `Order.enteredByRole/enteredByLogin/enteredAt` for own orders, DTO (login only for the company), partner mail hint, own-discount preview in the company article list; tests.
- [x] 6.3 Frontend: company manual order offers „Eigenbedarf“, hides the confirmation block and shows the discount per line for it; details show „Erfasst von“.
- [x] 6.4 Full test suite, JavaScript syntax check, `git diff --check`, `openspec validate partner-internal-order --strict`.
