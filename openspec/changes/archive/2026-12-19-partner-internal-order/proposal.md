## Why

The company asked where a partner orders goods for their own use (test feedback 03.11.2026, point 1), and the meeting of 16.11.2026 decided that every partner gets their own-order access automatically. The company specification (§10.2, BR-25–27, T-17–T-20) defines an own-purchase discount instead of a sales commission: it equals the partner's career-level rate for the article's commission model; for device models (PHYSIOTRON) it applies only after 15,000 cumulative PP from own purchases, including a manually recorded historical start value. Career levels, commission models and the rate matrix exist since `add-career-levels-and-commission-ledger`, so the discount can now be built on them (task 4T.2, Tobias).

## What Changes

- **Own customer „Eigenbedarf“:** every partner automatically owns exactly one end-customer record with the new origin `SELF`. Its master data (name, salutation, company name, e-mail, phone, billing address) are mirrored from the partner master data on every partner save; the partner cannot edit or delete it. It is pinned at the top of „Meine Endkunden“. Existing partners get it once at startup.
- **Own order:** an order for the own customer is an own order (order purpose `OWN`, otherwise `CUSTOMER`). It needs no double opt-in and no legal confirmation of a third party. It is blocked with „Bitte zuerst Ihre Stammdaten ergänzen.“ while e-mail, phone or a billing address with country AT/DE is missing. The partner places own orders in the portal; the company can enter them on the partner's behalf as a manual order (e.g. after a phone call) with the same rules. The order stores who entered it (role, login, time), details show it, and the partner mail says when the company entered it. The shop cannot place own orders.
- **Own-purchase discount rate:** the rate matrix (level × commission model) gets a third value „Eigenrabatt“. Empty means it follows the sales rate; an entered value (0–100, two decimals) overrides it. Articles without commission model get no discount.
- **Threshold per commission model:** the company can set „Eigenrabatt ab kumulierten PP“ per commission model (empty = immediately). The partner's cumulative own-purchase PP = start value + PP of their **fulfilled** own orders (assumption instead of „paid“ until a payment date exists, new deviation A-15). The order that reaches the threshold is not yet discounted.
- **PP start value per partner:** the company records a historical start value with mandatory reason; every change is kept with old/new value, actor and time (BR-27). The partner sees value and progress read-only.
- **Price and snapshot:** each own-order line stores the applied discount rate and the discounted net unit price; gross is derived from it. Rounding half up to cents per line. Rate and threshold state are taken at order time.
- **Commission ledger:** own-order lines book their `SALE` movement with PP and QP but rate 0 and amount 0 — the discount replaces the commission (assumption until the company answers). QP of own orders count for promotion.
- **Training interplay:** a line with an applied discount > 0 is marked so that the instruction process (4C.2, Chris) creates no commission-relevant instruction case and no training bonus (§10.2, BR-26).
- **Display:** own orders carry the badge „Eigenbestellung“ in partner and company order lists, details, confirmation, print document and CSV export; lists are filterable by it. The partner dashboard shows own orders separately and excludes them from sales revenue. Order mails go only to the partner (one mail, no separate customer mail). The company sees the own customer marked „Eigenbedarf“ in the end-customer list and export.
- Documentation: deviation A-15 (fulfilled instead of paid, no reduction by withdrawals yet) and questions to the company.

Not in this change: reduction of the cumulative PP by withdrawals/returns (follows 5T.2), payment date (B-07), promotions and vouchers (BR-23/24), own orders through the shop, the instruction-process exclusion itself (Chris, 4C.2 — this change only provides the marker).

## Capabilities

### New Capabilities

- `partner-own-order`: own customer „Eigenbedarf“, own-order rules, discount rate resolution, threshold with cumulative PP and start value, discounted price snapshot.

### Modified Capabilities

- `customer-management`: origin `SELF`; own customer pinned, mirrored from partner data, not editable or deletable.
- `customer-double-opt-in`: own customer is exempt from the DOI order block.
- `order-management`: order purpose `OWN`/`CUSTOMER` with badge and filter; legal confirmation not required for own orders.
- `career-levels`: rate matrix gains the optional own-discount rate.
- `commission-models`: optional own-discount threshold per model.
- `commission-ledger`: own-order lines are booked with rate 0.
- `partner-dashboard`: own orders shown separately, not counted as sales revenue; threshold progress.
- `company-customer-management`: own customer marked „Eigenbedarf“ and read-only.
- `data-export`: order export shows purpose and discount; customer export marks the own customer.

## Impact

- Backend: `KundeOrigin.SELF`, `Order.purpose`, `OrderItem` columns for discount rate and discounted net price, `CareerLevelRate.ownDiscountPercent`, `CommissionModel.ownDiscountThresholdPp`, new `PartnerOwnPurchaseStart` history entity; `OrderService`, `CommissionService`, `KundeService`, `PartnerService` (mirror on save), `DashboardService`, export services, startup migration, `DemoDataSeeder`.
- API: rate and model requests gain the new fields; company endpoint for the PP start value; partner endpoint for own-discount progress; order DTOs gain purpose and discount fields.
- Frontend: rate matrix, model form, partner detail (start value), „Meine Endkunden“ pinned row, order wizard (no legal step for own orders, discount shown in cart and review), order lists/badge/filter, dashboard.
- Schema: three nullable columns, one enum value, one purpose column (existing orders `CUSTOMER`), one new table.
- Coordination: Chris reads the line's applied discount in 4C.2.
