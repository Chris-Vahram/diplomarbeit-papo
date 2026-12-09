## Context

See proposal.md – Why. `Partner.name` (NOT NULL) is read in ~15 backend classes (orders, mail, CSV export, dashboard, shop, DOI) and several frontend pages. `Address` (`street`, `houseNumber`, `postalCode`, `city`, `country`) is embedded in `Partner` (columns NOT NULL) and `Kunde` (nullable columns); `ShopCustomerAccount` has its own `street`/`housenumber` columns. `AddressRequest`, `address-fields.js` and `format.js` serve all address forms. Schema is Hibernate `update`; migrations are idempotent startup services (pattern: `ArticleMasterMigrationService`, set-based native SQL). Only demo data on the VM.

Decisions by Chris on 09.12.2026: person fields plus optional company name; one-line street for partners and end customers.

## Goals / Non-Goals

**Goals:** person name fields, one derived display name, one-line street everywhere, safe migration and rollback.

**Non-Goals:** further §8.3 end-customer fields (2T), company name for end customers, BMD export format, changing the partner number or logins.

## Decisions

### D1 Company name keeps the old column
`Partner.companyName` maps to the existing column `name` (`@Column(name = "name")`, nullable); new columns `salutation` (enum `HERR|FRAU|DIVERS`, string), `title_prefix`, `first_name`, `last_name`, `title_suffix`. Keeping the column avoids copying data and lets an older image still read a name.
*Alternative:* new column and drop `name` — needs a data copy and breaks rollback.

### D2 One display name method
`Partner.displayName()` returns the trimmed company name if set, otherwise `[titlePrefix] firstName lastName[, titleSuffix]` with blanks skipped. Every former `partner.name` read (DTOs, mail, CSV, dashboard, shop, DOI, shop identifier suggestion) calls it; DTOs keep a `name` property holding the display name so frontend readers stay unchanged, and add the separate fields for the company form. Partner list search (JPQL in `PartnerService`) matches `lower(name)`, `lower(firstName)`, `lower(lastName)`.

### D3 One-line street in the shared address
`Address.houseNumber` and `AddressRequest.houseNumber` are removed; `street` carries „Straße und Hausnummer“ (`@NotBlank(message = "Straße und Hausnummer ist erforderlich.")`, max 255). `ShopCustomerAccount`, shop order request/DTOs and customer DTOs drop `houseNumber`. Frontend: `address-fields.js` renders one wide field „Straße und Hausnummer“, `format.js` formats `street, postalCode city, country`; shop checkout and account page use the same field.

### D4 Migration (set-based, every startup)
`PartnerMasterDataMigrationService.migrate()` after `ArticleMasterMigrationService`:
1. `alter table partner alter column name drop not null` and `alter table partner alter column housenumber drop not null` (idempotent in PostgreSQL).
2. `update partner set last_name = name where last_name is null`.
3. For `partner`, `kunde`, `shop_customer_account`: `update … set street = trim(street || ' ' || housenumber), housenumber = null where housenumber is not null and trim(housenumber) <> ''`, then `… set housenumber = null where housenumber is not null` for blank values.
Rows written by an older image after a rollback are picked up by the same statements on the next start.

### D5 Validation and form
`PartnerRequest`: `firstName`, `lastName` `@NotBlank` with German messages, titles max 50, salutation parsed to the enum (unknown → 400 „Bitte eine gültige Anrede wählen.“), `companyName` optional max 255. The partner self-edit (`PartnerContactRequest`) keeps editing contact data only; its address uses the one-line street.

## Risks / Trade-offs

- [Rollback] An older image requires a house number and a partner name when saving. Mitigation (Codex review 09.12.2026): rollback SQL in `docs/DEPLOYMENT.md` sets the placeholder `-` and fills missing names; the migration drops `-` instead of joining it on re-upgrade. Rehearsed.
- [Long legacy streets] Joined values can exceed 255 characters; the street columns are widened to 512 before joining, input stays limited to 255.
- [Open checkout tabs during deploy] Requests may still send `houseNumber`; portal addresses, shop checkout and shop profile append it to the street during the rollout.
- [Older image creates partners] It writes only `name`; the next start copies it to last name (D4 step 2).
- [Overlap with Tobias' 2T] 2T changes end-customer fields on top of this; merge this first or rebase 2T.
- [Search by first/last name] Small table (~100–200 partners); no index needed.

## Migration Plan

1. Pre-merge rehearsal like `extend-article-master` D10: main JAR with demo seed → new JAR → restart → main JAR creates a partner with house number → new JAR; check names, display names, joined addresses and unchanged orders.
2. Deploy; verify on the VM that partners show the same display names and addresses read „Straße Nummer“.
3. Rollback: previous image; see risks.
