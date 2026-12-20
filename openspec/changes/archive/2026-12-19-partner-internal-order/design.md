## Context

Today every order needs a Kunde owned by the partner (`Order.kunde` is mandatory); customer snapshot, DOI check, legal confirmation, mails, print document and exports all read it. Since `add-career-levels-and-commission-ledger` each partner has one career level, articles reference a `CommissionModel`, and `CareerLevelRate` stores sales and training-bonus rate per level × model. `OrderService.createOrder` snapshots price, PP, QP and commission model per line and `CommissionService.bookOrder` books one `SALE` movement per line.

The company specification (§10.2, BR-25–27, T-17–T-20) wants an own-purchase discount equal to the level rate, and for device models a threshold of 15,000 cumulative PP from paid own purchases including a manual start value. The meeting of 16.11.2026 asks that every partner has the own order available automatically. Tobias decided on 19.12.2026: separate own-discount column that follows the sales rate when empty, partner data mirrored continuously, no legal confirmation for own orders, blocking on missing master data, pinned own customer, and threshold counting fulfilled instead of paid orders.

## Goals / Non-Goals

**Goals:**
- One own customer per partner, always current, reusing the existing order path.
- Configurable own-discount rate per level × model and threshold per model, without hard-coded model codes.
- Discount stored per line at order time; no commission on own orders.
- A stable line marker for Chris' instruction process (4C.2).

**Non-Goals:**
- Payment date, reduction by withdrawals/returns (5T.2), settlement (B-07).
- Promotions, vouchers (BR-23/24).
- Own orders via shop.
- Implementing the instruction-process exclusion itself (4C.2).

## Decisions

### D1 Own customer as Kunde with origin `SELF`
A Kunde row with `origin = SELF`, `doiStatus = null`, owned by the partner. Alternative: nullable `Order.kunde` plus a flag. Rejected: every consumer of `order.kunde` (snapshot, lists, print, mails, CSV, filters) would need a null branch. With a real row the existing path keeps working, and only DOI, legal confirmation, edit/delete and mail recipients need an exception keyed on origin.

### D2 Mirror on partner save instead of reading at runtime
`OwnCustomerService.sync(partner)` copies type, company name, salutation, names, e-mail, phone and address into the own Kunde and is called in the same transaction from every partner write path (company create/update, partner self-edit, import, startup migration). Alternative: own Kunde without data, resolved from the partner on every read. Rejected: lists, search, export and DTOs read Kunde fields directly; runtime resolution would touch all of them. Mirroring keeps the behaviour „laufend übernommen" because the copy cannot drift: Kunde edits on `SELF` are rejected (409), and the partner is the only writer. Order snapshots then come from the mirrored Kunde as usual. Titles are not mirrored (Kunde has none). Kunde validation (`Mandatory customer fields`) is not applied to `SELF`; completeness is checked on ordering (D5).

### D3 Purpose separate from origin
`Order.purpose` (`CUSTOMER`/`OWN`, not null, migrated to `CUSTOMER`) next to `origin` (`INTERNAL`/`SHOP`). Origin says where an order was entered, purpose what it is for; mixing them into one enum would make „Shop + Eigen" unrepresentable once it is requested. Purpose is derived on the server from `kunde.origin == SELF`, never sent by the client.

### D4 Rates and threshold on existing entities
- `CareerLevelRate.ownDiscountPercent` nullable; null = follow `salesPercent`. Resolution: `own ?? sales ?? 0`. Following instead of copying means a later sales-rate change moves the discount with it unless overridden, as decided.
- `CommissionModel.ownDiscountThresholdPp` nullable; null = no threshold. Generic per model, so PHYSIOTRON is just data.
- `Partner.ownPurchaseStartPp` (not null, default 0) plus append-only `PartnerOwnPurchaseStartChange` (partner, old, new, reason, actor, time), following the `PartnerLevelChange` pattern.

### D5 Order flow for own orders
In `createForPartner`: if `kunde.origin == SELF` → check master data completeness (e-mail, phone, street, postal code, city, country AT/DE; 409 with a message depending on the actor) → skip DOI and legal confirmation → `purpose = OWN`. The same path serves the partner and the company manual order (`createForPartnerId`, inactive partners still rejected); only the shop rejects `SELF` with 400. Price zone follows the mirrored country as for other portal orders. Extended on 19.12.2026 by Tobias: the company may enter own orders on the partner's behalf (D11).

### D11 Who entered an own order
Own orders store no `OrderConfirmation`, so the order itself keeps `enteredByRole` (`PARTNER`/`COMPANY`), `enteredByLogin` and `enteredAt`, set only for own orders. Company responses show role and login, partner responses only the role (the company login is not sent to partners, like the confirmation record). The partner notice mail adds „Die Firma hat diese Eigenbestellung in Ihrem Namen erfasst.“ when the role is `COMPANY`. The company manual form reuses the partner preview: its article list gains the own-discount preview fields and the form hides the confirmation block for `SELF`. Alternative: an `OrderConfirmation` row without ticks. Rejected: that record certifies three confirmations that were never given.

### D6 Discount on the line
After `item.snapshot(product, zone)`: compute the rate (D4, threshold D7), store `ownDiscountPercent` and `undiscountedNetSnapshot`, then set `unitNetSnapshot` to the discounted net (half up, four decimals) and recompute `unitPriceSnapshot` via `ArticleTax.grossFromNet`. Alternative: keep `unitNetSnapshot` undiscounted and add a discounted column. Rejected: totals, print, mails and CSV all compute from `unitNetSnapshot`/`unitPriceSnapshot`, so storing the effective price there keeps them correct without changes; only the discount display reads the two new columns. Customer-order lines leave both columns null.

### D7 Cumulative PP and threshold check
`OwnPurchaseService.cumulativePp(partner)` = `ownPurchaseStartPp` + sum of `ppSnapshot × quantity` over lines of orders with `purpose = OWN` and `status = fulfilled`, all models together. Evaluated once per order before the lines are priced, so the order that reaches the threshold itself stays undiscounted (T-19 „ab Erreichen“). Fulfilled instead of paid is deviation A-15.

### D8 Commission booking
`CommissionService.bookOrder` books rate 0 / amount 0 for `OWN` lines; PP and QP unchanged, so QP count for promotion via the existing fulfilled-order rule (assumption until the company answers).

### D9 Marker for 4C.2
The marker is `OrderItem.ownDiscountPercent > 0`. Chris' instruction process reads it from the stored line; no new flag, no dependency on the current rate matrix.

### D10 Mails
`orderEmailService.queueForNewOrder` and the shipping confirmation skip the customer mail for `OWN` and send the partner notice with badge and discount. Avoids two mails to the same address.

## Risks / Trade-offs

- [Fulfilled ≠ paid; withdrawals don't reduce PP] → A-15 documented, question to the company, 5T.2 adds negative bookings later.
- [Partner master data incomplete for many existing partners] → ordering blocked with a clear hint and link; dashboard and „Meine Endkunden“ show „Stammdaten ergänzen“.
- [Missed write path leaves the mirror stale] → single `sync` method, test per path (company edit, self-edit, import), plus idempotent startup sync.
- [Rounding of discount differs from company invoice] → half up on net, four decimals, recorded as assumption; adjust when the company answers.
- [Own customer visible to code that iterates Kunden, e.g. DOI scheduler, dormancy] → explicit `origin != SELF` filters and tests for DOI jobs, dormancy and confirmed-customer export selection.

## Migration Plan

1. Hibernate `update` adds nullable columns, the `purpose` column and the history table.
2. Startup migration (pattern of `OriginMigrationService`): set `purpose = CUSTOMER` where null, create and sync one `SELF` Kunde per partner, idempotent.
3. No backfill of discounts on existing orders.
4. Rollback: older image ignores new columns; `SELF` Kunden would appear as ordinary customers without DOI status, so roll back only together with a cleanup or keep the new image.

## Open Questions

To the company (assumptions until answered, see A-15):
- Do QP from own purchases count for the career level? (assumed yes)
- Does an own order without discount (device below threshold) earn commission? (assumed no)
- Basis and rounding of the discount (assumed net, half up)?
- Does the threshold apply over the whole partnership, not per settlement year? (assumed yes)

To Chris: is `ownDiscountPercent > 0` on the line enough as the 4C.2 exclusion signal?
