## Why

The company's specification (Pflichtenheft V1.2, §8.3 "Mindestdaten Neukunde") requires salutation, first and last name, e-mail, telephone, billing address, delivery address if different, country, language and creation date for every new end customer. The test and change list of 03.11.2026, point 16, adds that an end customer can be a company: customer type private/company, company name and a separate contact person. Today a portal end customer only requires last name, address and e-mail (deviation A-02, explicitly provisional). Task 2T.a of the task plan; 2T.b (`snapshot-order-addresses`) builds on it.

## What Changes

- Customer type „Privat“ / „Firma“ (default „Privat“). For „Firma“ a company name is required; salutation, first and last name then describe the contact person.
- Salutation (Herr, Frau, Divers; same values as the partner), first name and telephone become required for portal end customers on creation and on every edit.
- Country of the billing address becomes a selection limited to Österreich (`AT`) and Deutschland (`DE`), stored as ISO code. Question to the company: are other countries needed?
- Language „Deutsch“ / „Englisch“ (default „Deutsch“), stored only; no translated mails or pages.
- Optional different delivery address („Lieferadresse weicht ab“), same fields and country selection as the billing address. Until 2T.b, order confirmation, order mails and printed documents read the delivery address live from the customer.
- Creation date stored for every new end customer; existing customers show „vor Einführung erfasst“.
- One customer display name everywhere a customer is named (lists, order wizard, order views, mails, CSV export, print): company name for „Firma“, otherwise first and last name.
- Startup migration: existing customers become „Privat“; unambiguous country texts („Österreich“, „Deutschland“ and their codes/English names) become `AT`/`DE`; other values stay unchanged and must be chosen again in the edit form.
- Existing portal customers missing any of the new required data get a non-blocking hint „Angaben ergänzen“; ordering stays possible in this change.
- DOI expiry keeps last name, first name, e-mail, customer type and company name; salutation, telephone, both addresses and language are deleted.
- **BREAKING (API):** `POST/PUT /api/partner/customers` require the new fields for portal customers; the country must be `AT` or `DE`.

Not in this change: address snapshot on the order and price zone by country (2T.b), VAT-ID or reverse charge for company customers, translated content by language, changes to shop checkout and shop customer accounts.

## Capabilities

### New Capabilities

_None._

### Modified Capabilities

- `customer-management`: required fields, customer type with company name and contact person, country selection AT/DE, language, different delivery address, creation date, display name, hint for incomplete legacy data, migration.
- `customer-double-opt-in`: partial deletion on expiry keeps customer type and company name and also deletes salutation, delivery address and language.

## Impact

- Backend: `Kunde` (new fields, delivery address, `displayName()`), `KundeRequest`/`KundeDto`, `KundeService` (portal-only validation, shop path unchanged), `CustomerDoiService.expire`, order/customer mail content, `CsvExportService`, new `CustomerMasterDataMigrationService`, `DemoDataSeeder`.
- Frontend: `customer-dialog.js` (create/edit), `address-fields.js` (optional country select), `format.js` (code → country name), customer list, order wizard customer selection and confirmation block, `order-details.js`, `order-form.js`, partner dashboard and order list names.
- Docs: `Documentation/Abweichungen_Pflichtenheft.md` (close A-02, new A-09), `docs/DATA_MODEL.md`, `CLAUDE.md` key decision on Kunde, task plan.
- Reuses `Salutation` from the partner package.
