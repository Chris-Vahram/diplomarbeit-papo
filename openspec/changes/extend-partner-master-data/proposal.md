## Why

The reference company wants partner master data in a BMD-compatible shape (test and change list 03.11.2026, point 9): salutation, title before and after the name, first and last name as separate fields, and street with house number in one field. Today a partner has a single `name` (used as company name) and every address splits street and house number. Task 2C.1 of the task plan.

## What Changes

- Partner gets salutation (optional: Herr, Frau, Divers), title before the name (optional), first name (required), last name (required) and title after the name (optional). The previous `name` becomes the optional company name.
- One display name everywhere a partner is named (lists, dashboard, orders, e-mails, CSV export, shop, DOI page): company name if set, otherwise "Titel Vorname Nachname, Titel".
- **BREAKING (API):** every postal address uses one field "Straße und Hausnummer" (`street`) instead of `street` + `houseNumber` — partners, portal end customers, shop checkout and shop customer accounts. Decided by Chris on 09.12.2026 for partners and end customers.
- Partner import maps the new name fields and the single street field.
- Startup migration (set-based, idempotent): existing partners keep their name as company name and get it as last name until edited; existing addresses get street and house number joined.

Not in this change: other end-customer minimum fields of §8.3 (salutation, language, delivery address, customer type — Tobias' 2T), uploads of proofs by the company (2C.2), any BMD interface.

## Capabilities

### New Capabilities

- `postal-address`: one-line street with house number plus postal code, city and country for all addresses.

### Modified Capabilities

- `partner-management`: person name fields, optional company name and the derived display name.
- `customer-management`: end-customer address validation uses the one-line street.
- `data-import`: partner import fields for the name parts and the one-line street.

## Impact

- Backend: `Partner`, `PartnerRequest`/`PartnerDto`/`CompanyPartnerDto`, `PartnerService`, `Address`/`AddressRequest`, `Kunde` mapping, `ShopCustomerAccount` and shop DTOs/requests, `PartnerImportDefinition`, all readers of `partner.name`, demo seeder, new migration service.
- Frontend: partner form and list, partner profile, `address-fields.js` and `format.js`, customer forms, shop checkout and account page.
- Coordination: Tobias' 2T (end-customer fields) builds on the one-line street; merge order per task plan.
- Docs: `docs/DATA_MODEL.md`, `CLAUDE.md` key decision on partner data.
