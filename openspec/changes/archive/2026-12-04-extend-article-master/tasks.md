## 1. Price model and article fields (backend) — essential

- [x] 1.1 `ArticleTax`: DE rate set (19/7/0), four-decimal net helpers (`round4` net from gross, `grossFromNet`), `Line` with optional net and the D2 totals rule incl. legacy path and per-rate USt. Unit tests: spec scenarios "Net derivation at 20 percent", "Zero rate", "Multi-quantity line", legacy line 3 × 12.99 → net 32.48, round trip `grossFromNet(round4(g/1.2)) == g` for every gross from 0.01 to 999.99 at 20/13/10/0/19/7.
- [x] 1.2 Article-number helper (trim, pattern, `Locale.ROOT` upper case, reserved `PAPO-`). Unit tests: leading zeros, case-insensitive key, invalid characters, length 30/31, reserved prefix in any case.
- [x] 1.3 `Product`: `netPriceAt`/`netPriceDe` (`numeric(12,4)`), `taxRateDe`, `articleNumber`, `articleNumberNormalized`, `pp`, `qp`, `productGroup` (enum A–E), unique `(company_id, article_number_normalized)`; `price` set only via `grossFromNet`. Verify with task 4.3.
- [x] 1.4 `ProductRequest`/`ProductDto`/`ProductService`: new fields, German messages from the specs, company-row lock before number check (D4), 409 translation of the unique constraint; partner/enablement/public DTOs get `articleNumber` and four-decimal net only, no PP/QP/group. REST tests: create/update, duplicate number same vs. other company, reserved prefix, DE pair validation, partner and public shop responses without PP/QP/group, two parallel creates with the same number → one 201, one 409.

## 2. Fachbereich catalog — essential

- [x] 2.1 `SpecialistArea` entity, service (tenant lookup, `lockAreas`, deactivation under the same lock) and `/api/company/specialist-areas` resource; `Product.specialistArea`. REST tests: create (code upper-cased), duplicate code/name, same code in two companies, foreign company id → 404 on management and "Fachbereich nicht gefunden." on article save, partner 403, inactive rejected on new assignment, deactivation keeps assignment.

## 3. Orders, totals and views — essential

- [x] 3.1 Order core (portal + shop): snapshot `unitNetSnapshot`, `ppSnapshot`, `qpSnapshot`, `productGroupSnapshot`; `Order.applyTotalsFromItems`, `OrderItemDto`, `ShopOrderConfirmationDto` and the order e-mail use D2. Tests: portal and shop order of 3 × net 10.8250 → 38.97 / 32.48 / 6.49 and commission 3.25; article with DE prices stores AT values; later article change leaves order and commission unchanged; legacy order (no net snapshot) keeps net 32.48 in details.
- [x] 3.2 Frontend totals: `price.js` `cartTotals` and the shop cart keep the gross-derived rule (D2, revised after Codex review; no code change). Verify: browser check partner order form and shop cart with the 3 × 10.8250 article show 38.97 / 32.48 / 6.49, identical to the stored order and printed receipt.

## 4. Migration, demo data and upgrade rehearsal — essential

- [x] 4.1 `ArticleMasterMigrationService` (D9: net backfill, reconciliation with log, `PAPO-<id>` numbers, PP/QP 0, group E) after `ArticleTaxMigrationService`. Tests: legacy articles 12.00 and 12.99 keep gross, get net 10.0000/10.8250; gross edited behind the service's back is reconciled; id 1000000 → "PAPO-1000000"; second run changes nothing; order totals and commission records unchanged.
- [x] 4.2 `DemoDataSeeder`: explicit numbers (some with leading zeros), net prices, DE prices on some articles, PP/QP, groups, two generic Fachbereiche per demo company; article list marks `PAPO-` numbers „vorläufig“. Verify: `./mvnw test` green.
- [x] 4.3 Rehearsal D10 on local PostgreSQL with three JAR starts (main → new → new → main with gross edit → new). Record results in this task: constraints present and enforced, no null numbers/nets, gross prices, order totals and commission identical to before, reconciliation log line.
  Ergebnis 04.12.2026 (lokale PostgreSQL, Prod-Profil `update`, `SEED_DEMO_DATA=true`, `main` = `bd1687b`):
  vorher 8 Artikel Σ Brutto 335,40, 21 Bestellungen Σ 3931,20 / netto 3276,00 / USt 655,20, Provision Σ 317,98;
  nach neuem JAR identisch, alle Artikel mit Nummer (`PAPO-1`…`PAPO-8`), Netto und Gruppe; Constraints
  `uk_product_company_article_number`, `uk_specialist_area_code`, `uk_specialist_area_name` vorhanden, Duplikat
  „x1“/„X1“ von der DB abgewiesen. Zweiter Start ohne Änderung. Bruttoänderung auf 24,00 durch die alte Version
  → nächster Start setzt Netto 20,0000 und protokolliert den Abgleich. Nur eine Demofirma (NORMAL-Modus seedet keine zweite).
  Wiederholt 05.12.2026 nach mengenbasierter Migration mit 20 000 zusätzlichen Artikeln: alle 20 008 Artikel
  mit Nummer und Netto, kein Brutto verändert, Start 2,2 s (ohne Zusatzartikel 1,8 s), Abgleich wie oben.

## 5. Import — essential

- [x] 5.1 `ProductImportDefinition`/resource: new fields and aliases, number identity (file duplicate, existing, missing, reserved), required `priceType`, gross → four-decimal net per zone, Fachbereich by code with tenant scope and lock, commit order from D8 with conflict → full rollback report. Tests with CSV and XLSX fixtures for every data-import scenario, plus: two concurrent commits with an overlapping number, import racing a manual save of the same number, Fachbereich deactivation racing a commit, foreign-only code.

## 6. Frontend — essential

- [x] 6.1 Company article form and list (`company-product-list-page.js`): article number, AT net + tax rate (gross shown live), optional DE net + tax rate, PP, QP, product group, Fachbereich select; list shows number (with „vorläufig“ for `PAPO-`), Fachbereich code, net/gross; search by number. Browser check at 1280 px and 390 px with company-demo.
- [x] 6.2 Fachbereich section on `company-category-list-page.js` (list, create, rename, activate/deactivate). Browser check.
- [x] 6.3 Import page: new target fields, price type preselected „Netto“ and always sent. Partner „Meine Artikel“: number column and search. Browser check with partner-demo.

## 7. Documentation and completion — essential

- [x] 7.1 `CLAUDE.md` key decisions (net master with four decimals, article number, zone AT), data model doc, `Documentation/Abweichungen_Pflichtenheft.md` entry A-04 (zone always AT, DE optional, igL/reverse charge and the other §5.1 fields deferred), "Vor echten Daten" checklist step "PAPO-Nummern ersetzen" in `Specification/CONTINUATION_PROMPT.md`; remove `openspec/changes/add-unique-bmd-article-number/` as superseded.
- [x] 7.2 Full check: `./mvnw package`, `node --check` on changed JS, `openspec validate extend-article-master --strict`, `git diff --check`, partnerportal-quality review and Codex review of the diff; fix findings.

## Workflow follow-up

- After merge: VM check from design.md Migration Plan step 3 (both demo companies).
- Archive `extend-article-master` as the last commit on the feature branch.
