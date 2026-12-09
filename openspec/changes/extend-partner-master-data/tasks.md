## 1. Backend — essential

- [x] 1.1 `Address`/`AddressRequest` without `houseNumber` (one-line `street`, German message, max 255); `ShopCustomerAccount`, shop order request/confirmation/customer DTOs and `Kunde` readers adjusted. Tests: customer create/edit and shop checkout/account with one-line street; missing street → "Straße und Hausnummer ist erforderlich.".
- [x] 1.2 `Partner`: `companyName` on column `name`, `salutation` enum, `titlePrefix`, `firstName`, `lastName`, `titleSuffix`, `displayName()`; unit test for display-name rules (company name wins, titles, blanks).
- [x] 1.3 `PartnerRequest`/`PartnerDto`/`CompanyPartnerDto`/`PartnerService`: new fields with German validation, DTO `name` = display name, search over company name, first and last name. REST tests: create person partner, missing first/last name, invalid salutation, search by last name, existing partner tests updated.
- [x] 1.4 Replace every `partner.name` read with `displayName()` (orders, mail, CSV export, dashboard, shop, DOI, shop identifier); verify with `grep` that no read remains and existing order/mail/export/shop tests stay green.
- [x] 1.5 `PartnerImportDefinition`: salutation, titles, first/last name, company name, one-line street; tests for a person row, missing last name, unknown salutation.

## 2. Migration and demo data — essential

- [x] 2.1 `PartnerMasterDataMigrationService` (D4) after `ArticleMasterMigrationService`; test: legacy partner with name only and addresses with house number in partner, Kunde and shop account → spec values; second run unchanged.
- [x] 2.2 `DemoDataSeeder`: partners with person fields (one with company name, one person with titles), one-line addresses for partners, customers and shop data. Verify `./mvnw test` green.
- [x] 2.3 Rehearsal (design Migration Plan 1) on local PostgreSQL; record results in this task.
  Ergebnis 09.12.2026 (Prod-Profil `update`, `main` = `42322b0`): 3 Partner behalten Firmennamen, Nachname = Firmenname,
  Adressen „Ringstraße 5“, „Industriezeile 3“, „Hauptstraße 12“; 10 Endkunden zusammengeführt, keine Hausnummer übrig;
  `name` und `housenumber` nullable; 21 Bestellungen Σ 3931,20 / netto 3276,00 unverändert. Zweiter Start ohne Fehler.
  Schreibt eine alte Version danach einen Endkunden mit Hausnummer („Altweg“/„7“) und einen Partner ohne Nachnamen,
  führt der nächste Start zu „Altweg 7“ bzw. Nachname = Firmenname.
  Nach Codex-Review: Altstraße mit 255 Zeichen + „12“ → 258 Zeichen, Start ohne Fehler. Rollback-SQL aus
  `docs/DEPLOYMENT.md` → alte Version startet, Partner haben Hausnummer „-“ und Namen; erneutes Upgrade verwirft „-“,
  Personen-Partner behält Vor-/Nachname, keine Straße endet auf „ -“.

## 3. Frontend — essential

- [x] 3.1 `address-fields.js` and `format.js` one-line street; customer forms, partner profile, shop checkout and account page. Browser check at 1280 px and 390 px.
- [x] 3.2 Company partner form and list: salutation select, titles, first/last name, company name; list shows display name. Browser check with company-demo.

## 4. Documentation and completion — essential

- [x] 4.1 `docs/DATA_MODEL.md`, `CLAUDE.md` key decision (partner = person fields + optional company name; one-line street), short note to Tobias about the address change for 2T.
- [x] 4.2 Full check: `./mvnw package -Dquarkus.http.test-port=8091`, `node --check` on changed JS, `openspec validate extend-partner-master-data --strict`, `git diff --check`, partnerportal-quality and Codex review; fix findings.

## Workflow follow-up

- After merge: VM check from design.md Migration Plan step 2.
- Archive as last commit on the feature branch.
