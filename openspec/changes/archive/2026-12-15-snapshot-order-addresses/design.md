## Context

See proposal.md – Why. Builds on `add-customer-master-data` (2T.a): `Kunde` has customer type, company name, salutation, billing `address`, optional `deliveryAddress`, `effectiveDeliveryAddress()`, `displayName()`/`contactLine()`, and portal countries are `AT`/`DE`. `Order` references `kunde` only; mails (`OrderEmailContent`), print/detail views (`order-form.js`, `order-details.js`), `CsvExportService` and shop order DTOs read the live customer. `OrderItem.snapshot(product)` always copies zone AT (`price`, `taxRatePercent`, `netPriceAt`); `Product` holds optional `netPriceDe`/`taxRateDe` (both or neither). `ArticleTax` derives gross from net. Totals: `Order.applyTotalsFromItems()` from gross snapshots. Partner catalog and cart compute totals and the commission preview client-side in cents. Schema Hibernate `update`, startup migrations set-based and idempotent. Only demo data on the VM.

Decisions with Tobias on 15.12.2026: own change after 2T.a, backfill from current customer data, zone by country, question to the company billing vs. delivery country.

## Goals / Non-Goals

**Goals:** orders immutable against later customer edits; correct zone per portal order with server-side check; cart preview equals stored order; safe backfill.

**Non-Goals:** reverse charge / tax by customer type, shop zones, invoices, historical correction of backfilled orders.

## Decisions

### D1 Snapshot columns on `orders`
`Order` gets `customerType`, `customerCompanyName`, `customerSalutation`, `customerFirstName`, `customerLastName` and two embedded `Address` values with overridden nullable columns `billing_*` and `shipping_*`, plus `priceZone` (enum `PriceZone { AT, DE }`, string, nullable for legacy until backfill). `Order.snapshotCustomer(Kunde)` copies all of them at creation (partner order, company manual order, shop order). `Order.displayName()`/`contactLine()` mirror the `Kunde` rules on the snapshot; a shared static helper avoids duplicating the rules.
*Alternative:* separate `OrderCustomerSnapshot` entity — one-to-one join without benefit. *Alternative:* JSON column — not queryable, unlike the rest of the schema.

### D2 Readers switch to the snapshot
`OrderDto` exposes `customer` as a snapshot DTO (display name, contact line, billing, delivery) next to the existing `kunde` id/link data; mails, print, details, company order list, CSV export and shop confirmation/account views read it. `kunde` stays for scoping, dashboard grouping, commission and "Top-Endkunden".

### D3 Zone selection and check in `OrderService`
`PriceZone.forPortal(Kunde)` → `DE` if `effectiveDeliveryAddress().country` equals `DE`, else `AT`; shop → `AT`. `requireOrderable` additionally rejects portal customers whose billing or delivery country is not `AT`/`DE` (409 „Bitte zuerst das Land des Endkunden ergänzen.“). Before persisting, every item is checked: zone `DE` and `product.netPriceDe == null` → 409 naming the article. `OrderItem.snapshot(product, zone)` copies `netPriceDe`, `taxRateDe` and the DE gross derived via `ArticleTax` for zone DE. Delivery country decides as working assumption (destination principle for goods to private customers); the company question stays open (A-04).
*Alternative:* billing country — simpler to explain but wrong for the typical "gift to another address" case.

### D4 Catalog and cart per zone
The partner catalog DTO gains `grossPriceDe` (derived, null without DE zone). The wizard knows the selected customer and computes the zone with the same rule as D3 (`deliveryAddress?.country ?? address.country`). Catalog, cart lines, totals and commission preview use the zone's gross price; lines without price in zone DE are flagged and block „Weiter“. The server stays authoritative (D3). Company manual order uses the same helper.

### D5 Backfill
`OrderCustomerSnapshotMigrationService` after `CustomerMasterDataMigrationService`: one `update orders o set … from kunde k where o.kunde_id = k.id and o.price_zone is null` copying name fields and `billing_*` from `k.address` and `shipping_*` from `coalesce(k.delivery_*, k.*)`, `price_zone = 'AT'`. `price_zone is null` marks "not yet snapshotted", so later edits are never copied again. Orders whose customer has no address keep empty address columns; views show „Adresse nicht gespeichert“. Items, totals and commissions untouched.

### D6 Shop country as selection
Added 15.12.2026 after the code review: a portal order for a shop customer took its zone from free text ("Deutschland" → AT, "DE" → DE). Checkout and customer profile get the portal selection „Österreich“/„Deutschland“ (`AT`/`DE`), the server accepts only these (400 „Bitte ein gültiges Land wählen.“). `CustomerMasterDataMigrationService` converts unambiguous texts of shop customers and shop accounts as it already does for portal customers; unclear texts stay and block portal orders like for portal customers (`requireOrderable` no longer exempts shop customers from the country check). Shop orders stay on zone AT; a public price per zone is a separate decision.
*Alternative:* map free text when choosing the zone — keeps new free text coming in and two rules for one field.

## Risks / Trade-offs

- [Backfill not historically exact] Customers edited before the change appear in old orders with their current data. → Documented as limit in `Abweichungen_Pflichtenheft.md`; only demo data exists.
- [Client/server zone mismatch] Customer edited in another tab between selection and submission. → Server decides; on mismatch the order is stored with the server zone and the stored totals; the success view shows the stored totals. Acceptable because the confirmation step re-reads the customer.
- [DE totals rounding] Gross DE is derived per unit like AT (`ArticleTax`), so preview and server use the same unit gross. → Test with 9.50 / 19 % → 11.31.
- [Shop customers outside AT/DE] They can no longer order in the shop. → Same open company question as A-09 (countries delivered); documented there.
- [Rollback] An older image ignores snapshot columns and reads the live customer; orders it creates have `price_zone` null and are backfilled on the next start.
- [Commission on DE orders] Commission stays percent of gross order value, now in DE prices. → Consistent with current rule; mention in A-04.

## Migration Plan

1. Merge and archive `add-customer-master-data` first; rebase this branch.
2. Local rehearsal in prod profile: `main` JAR with demo seed → new JAR; check all orders have zone `AT`, snapshots equal customer data, totals/commissions unchanged; edit a customer and restart → snapshot unchanged.
3. Deploy; on the VM create an order for a DE customer with an article with DE zone and check mail and print.
4. Rollback: previous image; see risks.

## Open Questions

- Company: billing or delivery country decides the price zone? (A-04)
- Company: commission on DE orders on DE gross value? (A-04)
