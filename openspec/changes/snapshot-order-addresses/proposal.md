## Why

The test and change list of 03.11.2026, point 16, requires that customer type, company name and contact person are carried over correctly into the order and its billing address. Today an order only references its end customer: every later edit of the customer changes the name and address shown in old orders, mails and printed documents, and since `add-customer-master-data` there is also a separate delivery address. In addition every order uses price zone AT (deviation A-04, „Für die Zonenwahl fehlt noch das Land des Endkunden“); with the country now stored as `AT`/`DE` the zone can follow the customer. Task 2T.b of the task plan; requires `add-customer-master-data` to be merged and archived first.

## What Changes

- On submission every order stores a snapshot of the end customer: customer type, company name, salutation, first and last name, billing address and delivery address (the billing address when there is no different one).
- Order detail views, printed document, order mails, CSV export and shop order views read name and addresses from the snapshot, no longer from the current customer record.
- **BREAKING (behaviour):** editing an end customer no longer changes existing orders.
- Price zone per order: portal orders use zone `DE` when the delivery country is `DE`, otherwise `AT`; the zone is stored on the order. Question to the company: billing or delivery country? Shop orders stay on zone AT.
- Articles without a DE zone cannot be ordered for a customer with delivery country `DE`; the catalog shows them as „Kein Preis für Deutschland“ and the server rejects them.
- Catalog, cart and commission preview show the prices of the zone of the selected customer.
- A portal customer without country `AT`/`DE` can no longer be ordered for („Bitte zuerst das Land des Endkunden ergänzen.“).
- Shop checkout and shop customer profile use the same country selection „Österreich“/„Deutschland“ (`AT`/`DE`) instead of free text; unambiguous existing shop countries are converted once. Shop orders keep zone AT. Added after the code review of 15.12.2026: a portal order for a shop customer otherwise depended on how the country was typed.
- One-time backfill: existing orders get the snapshot from the current customer data and zone `AT`; documented as a limit (not historically exact).

Not in this change: reverse charge or tax rules by customer type, zone selection for shop orders, invoices.

## Capabilities

### New Capabilities

_None._

### Modified Capabilities

- `order-management`: customer and address snapshot on the order, price zone by delivery country, backfill of existing orders.
- `partner-order-cart`: catalog and cart prices follow the zone of the selected customer; articles without DE zone are not orderable for DE customers.
- `customer-management`: editing a customer no longer changes existing orders; a missing country blocks ordering.
- `shop-checkout`: country as selection AT/DE, validated server-side.
- `shop-customer-accounts`: profile country as selection AT/DE.

## Impact

- Backend: `Order` (embedded snapshot fields, `priceZone`), `OrderItem.snapshot(product, zone)`, `OrderService` (zone selection, DE check, country block), company manual order, partner catalog DTO (DE gross price), `OrderDto`, `OrderEmailContent`, `CsvExportService`, shop order DTOs, new `OrderCustomerSnapshotMigrationService`.
- Shop: `ShopOrderService`/`ShopOrderRequest` and `ShopCustomerService` country validation, `shop-checkout.js` and `shop-account-page.js` country select, `CustomerMasterDataMigrationService` also for shop customers and accounts.
- Frontend: order wizard catalog/cart/commission preview, confirmation block, `order-details.js`, `order-form.js` print document, company order list, partner order list/dashboard names.
- Docs: `Documentation/Abweichungen_Pflichtenheft.md` A-04 update (question billing vs. delivery country) and new entry for the backfill limit, `docs/DATA_MODEL.md`, task plan.
