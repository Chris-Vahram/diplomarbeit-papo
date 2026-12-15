## 1. Backend — model and validation

- [x] 1.1 `CustomerType`, `CustomerLanguage`, `CustomerCountry` (labels, `label(String)` tolerant of other values); `Kunde`: `customerType`, `companyName`, `salutation`, `language`, `deliveryAddress` (overridden nullable `delivery_*` columns), `createdAt`, `displayName()`, `personName()`, `contactLine()`, `effectiveDeliveryAddress()` (design D1, D4, D5). Unit tests for display name, contact line and effective delivery address.
- [x] 1.2 `KundeRequest`/`KundeDto` with the new fields, `displayName` and `missingFields`; `KundeService.validatePortal` for create and update of portal customers, company name cleared for `PRIVAT`, `createdAt` set on creation (D3, D6). REST tests: complete private and company customer, each missing field, invalid telephone, unknown salutation, country "CH"/"Österreich" → 400, delivery address with missing postal code, type change to private clears company name, legacy customer edit requires the missing values.
- [x] 1.3 Shop path unchanged: shop checkout creates a `PRIVAT` customer without new required fields; existing shop tests green plus one test asserting type `PRIVAT` and `createdAt`.
- [x] 1.4 Replace every backend customer-name assembly with `displayName()`/`personName()`/`contactLine()` (order and customer mails, CSV export, shop DTOs); order mails use `effectiveDeliveryAddress()` and country labels. Verify with `grep` that no `kunde.firstName + …` concatenation remains; mail tests for a company customer greeting and a different delivery address.
- [x] 1.5 `CustomerDoiService.expire` clears salutation, delivery address and language, keeps type and company name (D8); extend the expiry test.

## 2. Migration and demo data

- [x] 2.1 `CustomerMasterDataMigrationService` after `PartnerMasterDataMigrationService` (D7); test: portal customers with " österreich", "Germany", "Ö" and a shop customer with "Österreich" → `AT`, `DE`, unchanged, unchanged; all typed `PRIVAT`; second run changes nothing.
- [x] 2.2 `DemoDataSeeder`: complete data for all demo customers (salutation, telephone, language, country `AT`), one company customer with contact person, one customer with different delivery address in `DE`. `./mvnw test -Dquarkus.http.test-port=8091` green.
- [x] 2.3 Rehearsal (design Migration Plan 1) on local PostgreSQL in prod profile; record results here.
  Ergebnis 15.12.2026 (Prod-Profil `update`, eigene DB, `main` = `b11d534` mit Demo-Seed): 10 Portal-Endkunden
  „Österreich“ plus eingefügte Fälle „ austria“, „germany“, „Ö“ (Portal) und „Österreich“ (Shop). Nach Start der neuen
  Version: alle 14 Typ `PRIVAT`; „Österreich“/„ austria“ → `AT`, „germany“ → `DE`, „Ö“ und Shop-„Österreich“
  unverändert, abgelaufener Kunde ohne Adresse unverändert; Anrede, Telefon, Sprache, Angelegt am leer; neue Spalten
  nullable. 21 Bestellungen Σ 3931,20 / netto 3276,00 unverändert. Zweiter Start: Prüfsumme der Tabelle `kunde`
  identisch. Rollback: alte Version startet auf dem migrierten Schema ohne Fehler.

## 3. Frontend

- [x] 3.1 `address-fields.js` option `countries` (select, „Bitte wählen“ for unknown values); `format.js` maps `AT`/`DE` to names; shared helper for one or two labelled address blocks.
- [x] 3.2 `customer-dialog.js` create/edit form per D9 (type radio, conditional company name and „Kontaktperson“ legend, salutation, telephone, language, delivery-address checkbox, „Angelegt am“); German validation messages; initial focus on the first field. Browser check at 1280 px and 390 px.
- [x] 3.3 Overview „Meine Endkunden“: display name, „Firma“ marker, badge „Angaben ergänzen“ with missing fields, search over company/first/last name.
- [x] 3.4 Display name and address blocks in order wizard selection and confirmation step, company manual order, order details, printed document, partner dashboard and order lists. Browser check: company customer with delivery address through a complete order as `partner-demo`, then in the company order view.
- [x] 3.5 Review feedback 15.12.2026: customer type radios side by side; wide dialog on one row-aligned grid with constant size for Privat/Firma and with/without delivery address, fitting 1280×900 without scrolling; „Straße“ and „Hausnummer“ as separate inputs in the end-customer form, joined into `street` (postal-address delta). Browser check at 1280 px and 390 px.

## 4. Documentation and completion

- [x] 4.1 `Documentation/Abweichungen_Pflichtenheft.md`: A-02 closed, new A-09 (only AT/DE, language stored only, no VAT-ID for company customers, legacy customers without invented data) with questions to the company; `docs/DATA_MODEL.md`; `CLAUDE.md` key decision on Kunde; task plan 2T.a status.
- [x] 4.2 `partnerportal-quality` review and `git diff --check`; fix findings.
