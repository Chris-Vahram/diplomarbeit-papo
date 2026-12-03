## 1. Price model and article fields (backend) — essential

- [ ] 1.1 `ArticleTax`: DE rate set (19/7/0), `grossFromNet` as the single gross helper, `totals` from net + gross lines (design D2); unit tests for the spec scenarios "Net derivation at 20 percent", "Zero rate", "Rounded gross per piece".
- [ ] 1.2 Article-number helper (trim, pattern, normalized upper case) with unit tests for leading zeros, case-insensitive duplicate key, invalid characters and length 30/31.
- [ ] 1.3 `Product`: `netPriceAt`, `netPriceDe`, `taxRateDe`, `articleNumber`, `articleNumberNormalized`, `pp`, `qp`, `productGroup` (enum A–E), unique constraint `(company_id, article_number_normalized)`; `price` set only via the gross helper. Verify: app starts on an existing dev database (`quarkus:dev` restart) without DDL errors.
- [ ] 1.4 `ProductRequest`/`ProductDto`/`ProductService`: new fields with German validation messages from the spec (duplicate number, DE zone incomplete, negative PP/QP, product group, tax rates); partner/enablement DTO gets `articleNumber` only. REST tests: create/update, duplicate number same company vs. other company, DE pair validation, partner response without PP/QP/group.

## 2. Fachbereich catalog — essential

- [ ] 2.1 `SpecialistArea` entity, service and `/api/company/specialist-areas` resource (list/create/update, active flag), tenant-scoped like categories; `Product.specialistArea` with active check on new assignment. REST tests: create (code upper-cased), duplicate code/name, foreign company 404, partner 403, deactivated keeps assignment, inactive rejected on new assignment.

## 3. Orders — essential

- [ ] 3.1 `OrderItem` snapshots `unitNetSnapshot`, `ppSnapshot`, `qpSnapshot`, `productGroupSnapshot` in the shared order core (portal + shop); `Order.applyTotalsFromItems` uses the net snapshot. Tests: portal and shop order store all snapshots and zone AT values for an article with DE prices; later article change leaves order and commission unchanged; commission basis = Σ net × qty.

## 4. Migration and demo data — essential

- [ ] 4.1 `ArticleMasterMigrationService` (design D9) called after `ArticleTaxMigrationService`; idempotent. Test: seeded legacy rows (gross 12.00 and 12.99, no number, item without net snapshot) → spec values; second run changes nothing; order totals and commission records unchanged.
- [ ] 4.2 `DemoDataSeeder`: explicit article numbers (with leading zeros), net prices, DE prices on some articles, PP/QP, product groups, two generic Fachbereiche per demo company. Verify: `./mvnw test` green with the seeder.

## 5. Import — essential

- [ ] 5.1 `ProductImportDefinition`/resource: new fields and aliases, identity by normalized article number (file duplicate, existing number, missing number), price type default `NET`, gross conversion per zone, Fachbereich by code, XLSX leading zeros. Import tests with CSV and XLSX fixtures for every scenario of the data-import delta; no partial persistence on rejected rows.

## 6. Frontend — essential

- [ ] 6.1 Company article form and list (`company-product-list-page.js`): article number, AT net + tax rate (gross shown live), optional DE net + tax rate, PP, QP, product group, Fachbereich select; list shows number, Fachbereich code, net/gross; search by number. Verify in the browser at 1280 px and 390 px with company-demo.
- [ ] 6.2 Fachbereich section on `company-category-list-page.js` (list, create, rename, activate/deactivate). Browser check create/rename/deactivate.
- [ ] 6.3 Import page: new target fields, price-type default "Netto". Partner "Meine Artikel": article number column and search. Browser check with partner-demo.

## 7. Documentation and completion — essential

- [ ] 7.1 `CLAUDE.md` key decisions (net master, article number, zone AT), data model doc, `Documentation/Abweichungen_Pflichtenheft.md` new entry A-04 (zone always AT, DE optional, igL/reverse charge and the other §5.1 fields deferred); remove `openspec/changes/add-unique-bmd-article-number/` as superseded.
- [ ] 7.2 Full check: `./mvnw package`, `node --check` on changed JS, `openspec validate extend-article-master --strict`, `git diff --check`, partnerportal-quality review; fix findings.

## Workflow follow-up

- After merge: VM check from design.md Migration Plan step 2 (both demo companies).
- Archive `extend-article-master` as the last commit on the feature branch.
