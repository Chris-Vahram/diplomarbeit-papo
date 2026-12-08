## 1. Backend — essential

- [x] 1.1 `Address`/`AddressRequest` without `houseNumber` (one-line `street`, German message, max 255); `ShopCustomerAccount`, shop order request/confirmation/customer DTOs and `Kunde` readers adjusted. Tests: customer create/edit and shop checkout/account with one-line street; missing street → "Straße und Hausnummer ist erforderlich.".
- [x] 1.2 `Partner`: `companyName` on column `name`, `salutation` enum, `titlePrefix`, `firstName`, `lastName`, `titleSuffix`, `displayName()`; unit test for display-name rules (company name wins, titles, blanks).
- [x] 1.3 `PartnerRequest`/`PartnerDto`/`CompanyPartnerDto`/`PartnerService`: new fields with German validation, DTO `name` = display name, search over company name, first and last name. REST tests: create person partner, missing first/last name, invalid salutation, search by last name, existing partner tests updated.
- [x] 1.4 Replace every `partner.name` read with `displayName()` (orders, mail, CSV export, dashboard, shop, DOI, shop identifier); verify with `grep` that no read remains and existing order/mail/export/shop tests stay green.
- [x] 1.5 `PartnerImportDefinition`: salutation, titles, first/last name, company name, one-line street; tests for a person row, missing last name, unknown salutation.

## 2. Migration and demo data — essential

- [x] 2.1 `PartnerMasterDataMigrationService` (D4) after `ArticleMasterMigrationService`; test: legacy partner with name only and addresses with house number in partner, Kunde and shop account → spec values; second run unchanged.
- [x] 2.2 `DemoDataSeeder`: partners with person fields (one with company name, one person with titles), one-line addresses for partners, customers and shop data. Verify `./mvnw test` green.
- [ ] 2.3 Rehearsal (design Migration Plan 1) on local PostgreSQL; record results in this task.

## 3. Frontend — essential

- [ ] 3.1 `address-fields.js` and `format.js` one-line street; customer forms, partner profile, shop checkout and account page. Browser check at 1280 px and 390 px.
- [ ] 3.2 Company partner form and list: salutation select, titles, first/last name, company name; list shows display name. Browser check with company-demo.

## 4. Documentation and completion — essential

- [ ] 4.1 `docs/DATA_MODEL.md`, `CLAUDE.md` key decision (partner = person fields + optional company name; one-line street), short note to Tobias about the address change for 2T.
- [ ] 4.2 Full check: `./mvnw package -Dquarkus.http.test-port=8091`, `node --check` on changed JS, `openspec validate extend-partner-master-data --strict`, `git diff --check`, partnerportal-quality and Codex review; fix findings.

## Workflow follow-up

- After merge: VM check from design.md Migration Plan step 2.
- Archive as last commit on the feature branch.
