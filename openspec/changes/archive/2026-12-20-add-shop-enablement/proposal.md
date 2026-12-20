## Why

Today every partner gets a shop record as soon as they open „Mein Webshop“, so the webshop is implicitly available to all partners of a company. A company with about 100 partners must be able to decide which partners may run a webshop at all, before any design, review or release work starts (explore session 19./20.12.2026). This also keeps the partner navigation clean: a partner without a webshop sees no webshop pages.

## What Changes

- The company enables the webshop function per partner („Webshop freischalten“), individually in the „Webshop“ dialog or for several selected partners at once in the partner management.
- **BREAKING** A shop record is created only by enablement; opening „Mein Webshop“ no longer creates one.
- Partners without enablement see no „Mein Webshop“, „Anfragen“ or „Webshop-Statistik“ in the navigation; the partner shop API answers 403.
- On single enablement the company confirms the suggested shop identifier; on bulk enablement identifiers are suggested and assigned automatically and can be changed individually afterwards.
- The company can revoke the enablement („Freischaltung zurücknehmen“): the shop goes offline, the webshop pages disappear for the partner, all shop data are kept, and a renewed enablement restores them. Revoking is separate from the existing takedown with reason.
- New status „Nicht freigeschaltet“ in neutral grey; enablement and revocation are recorded with actor and time.
- After enablement the existing process (design, release by the company) applies; `add-shop-change-review` later turns the release into submit → review → publish.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `partner-shop`: Shop record created only by company enablement; new requirements for single and bulk enablement and for revoking; new status „Nicht freigeschaltet“ with grey signal colour; company overview and partner navigation depend on enablement.

## Impact

- Backend `shop`: `PartnerShop` (enablement fields), `PartnerShopService` (no lazy creation, status order), `CompanyPartnerShopResource` (enable, bulk enable, revoke), `CompanyShopOverviewResource`, partner shop resources (403 without enablement), `ShopStatus`, `DemoDataSeeder`.
- Frontend: partner navigation and router guard for `/partner/shop*`, „Webshop“ dialog and multi-selection in `company-partner-list-page.js`, status colours.
- Depends on `unify-shop-publication` (merged first); prerequisite for `add-shop-change-review`.
