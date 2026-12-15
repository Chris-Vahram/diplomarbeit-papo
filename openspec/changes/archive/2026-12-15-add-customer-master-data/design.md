## Context

See proposal.md – Why. `Kunde` has `lastName` (NOT NULL), `firstName`, `email`, `phone`, an embedded `Address` (`street`, `postalCode`, `city`, `country`; country is free text such as „Österreich“), `ownerPartner`, `origin` (`PORTAL`/`SHOP`) and the DOI fields. `KundeRequest` is used by the partner endpoints and by `ShopOrderService` (shop checkout builds it itself and calls `KundeService.createEntity(…, KundeOrigin.SHOP)`). `AddressRequest`/`Address`, `address-fields.js` and `format.js` are shared with partners, company profile and shop. The customer name is assembled in four backend classes (`OrderEmailContent`, `CustomerEmailContent`, `CsvExportService`, shop DTOs) and five frontend modules. `KundeDto.dataIncomplete` (confirmed customer without address, set after reminder confirmation) blocks ordering in `OrderService.requireOrderable` and in the wizard. Schema is Hibernate `update`; migrations are idempotent startup services with set-based native SQL. Only demo data on the VM.

Decisions with Tobias on 15.12.2026: country only AT/DE as a selection (question to the company), language stored only, partner `Salutation` reused, no VAT-ID for company customers, contact person always required, unambiguous legacy countries mapped automatically and the rest chosen again, two changes (this one and `snapshot-order-addresses`).

## Goals / Non-Goals

**Goals:** all §8.3 fields plus customer type (point 16) for portal customers, one display name, no data loss in the migration, shop unchanged, delivery address already respected by orders.

**Non-Goals:** address snapshot on the order and price zone by country (2T.b), VAT-ID/reverse charge, translated content, company-wide customer overview (point 4), changes to `AddressRequest` for partners or shop.

## Decisions

### D1 New fields on `Kunde`
`customerType` (enum `CustomerType { PRIVAT("Privat"), FIRMA("Firma") }`, string, nullable column, migration fills `PRIVAT`), `companyName` (255), `salutation` (`at.papo.partnerportal.partner.Salutation`, string), `language` (enum `CustomerLanguage { DE("Deutsch"), EN("Englisch") }`, string), `deliveryAddress` (second embedded `Address` with overridden nullable columns `delivery_street` (512), `delivery_postal_code`, `delivery_city`, `delivery_country`), `createdAt` (`Instant`, nullable, set in `KundeService.createEntity` for portal and shop). All new columns nullable so existing rows and the shop path stay valid; required-ness lives in the service (D3).
*Alternative:* move `Salutation` to `common` — cosmetic package move touching partner import and seeder; not worth it here.

### D2 Country as ISO code inside the shared `Address`
The existing `country` column keeps its type and NOT NULL constraint; portal customers store `AT`/`DE`. `AddressRequest` stays unchanged (`@NotBlank`), so partner, company and shop addresses keep free text. A small `CustomerCountry { AT("Österreich"), DE("Deutschland") }` enum validates portal customer addresses and provides labels. Display: `format.js` and a backend helper `CustomerCountry.label(String)` map `AT`/`DE` to the name and return any other value unchanged, so shop customers and unclear legacy values still render.
*Alternative:* a new column `country_code` — duplicates data and needs a second migration in 2T.b. *Alternative:* restrict `AddressRequest` globally — would break partners and shop, which were not part of the decision.

### D3 Portal-only validation in `KundeService`
`KundeRequest` gets `customerType`, `companyName`, `salutation`, `language`, `deliveryAddress` (`@Valid AddressRequest`, nullable). Bean-validation annotations stay limited to what also holds for shop customers (last name, address, e-mail). `KundeService.validatePortal(request)` runs for create and update of `PORTAL` customers and raises 400 with German messages: „Anrede ist erforderlich.“, „Vorname ist erforderlich.“, „Telefonnummer ist erforderlich.“, „Telefonnummer ist ungültig.“ (regex `^[0-9 +/()\-]{1,30}$` and ≥ 6 digits), „Sprache ist erforderlich.“, „Kundentyp ist erforderlich.“, „Firmenname ist erforderlich.“, „Bitte Österreich oder Deutschland wählen.“ (billing and delivery). Salutation parsing reuses `Salutation.parse` („Bitte eine gültige Anrede wählen.“). For `PRIVAT` the company name is cleared. The shop path keeps `customerType = PRIVAT` and no further checks.
*Alternative:* a separate `PortalKundeRequest` record — duplicates mapping for little gain.

### D4 Display name in one place
`Kunde.displayName()` (company name for `FIRMA`, else `firstName lastName` trimmed), `Kunde.personName()` (first + last, for mail greetings) and `Kunde.contactLine()` („z. Hd. Frau Anna Huber“, only for `FIRMA`). All backend readers switch to these. `KundeDto` gains `displayName`, `customerType`, `companyName`, `salutation`, `language`, `deliveryAddress`, `createdAt`, `missingFields`; frontend readers use `displayName` instead of concatenating names. A frontend helper `customerAddressBlocks(kunde)` returns one or two labelled blocks (D5).

### D5 Delivery address read live until 2T.b
`Kunde.effectiveDeliveryAddress()` returns `deliveryAddress` or `address`. Order mails (`appendDelivery`), `kundeDetailsHtml` in the wizard confirmation and the company manual order, order details and the printed document show „Rechnungsadresse“ + „Lieferadresse“ when a delivery address exists, otherwise „Rechnungs- und Lieferadresse“. This keeps today's live-read behaviour; `snapshot-order-addresses` freezes both on the order.

### D6 Non-blocking hint vs. blocking state
`KundeDto.missingFields` lists German labels of data required by D3 that a confirmed `PORTAL` customer lacks (country counts as missing when not `AT`/`DE`). The overview shows the badge „Angaben ergänzen“ with the list as accessible description. `dataIncomplete` and `requireOrderable` stay unchanged (address missing → blocking). 2T.b will make a missing country blocking.
*Alternative:* reuse „Daten unvollständig“ — it already means "cannot order" in the wizard and list; mixing both meanings would confuse partners.

### D7 Migration
`CustomerMasterDataMigrationService.migrate()` after `PartnerMasterDataMigrationService`, native SQL:
1. `update kunde set customer_type = 'PRIVAT' where customer_type is null`.
2. `update kunde set country = 'AT' where origin = 'PORTAL' and lower(trim(country)) in ('österreich','oesterreich','austria','at') and country <> 'AT'`; same for `DE` with `('deutschland','germany','de')`.
Idempotent; shop rows untouched; nothing else is invented. Rollback-safe: an older image ignores the new columns and displays `AT` as text.

### D8 DOI expiry
`CustomerDoiService.expire` additionally clears `salutation`, `deliveryAddress` and `language`; keeps `customerType` and `companyName`. The DOI mail and partner notice greet with `personName()`.

### D9 Form
`customer-dialog.js`: order of fields — Kundentyp (radio Privat/Firma), Firmenname (only Firma), Anrede (select), Vorname, Nachname (legend „Kontaktperson“ for Firma), E-Mail, Telefon (`type="tel"`), Sprache (select, Deutsch preselected), Rechnungsadresse, checkbox „Lieferadresse weicht ab“ + second address block, „Angelegt am“ (edit only, read-only). `address-fields.js` gets an option `countries: [["AT","Österreich"],["DE","Deutschland"]]` that renders a select instead of the text field; an unknown stored value leaves the select on „Bitte wählen“. Review 15.12.2026: the dialog is wide (up to 72rem) and uses one shared 12-column grid, so fields line up in rows separated by lines between the sections: Kundentyp | Firmenname | Sprache; Anrede, Vorname, Nachname, E-Mail, Telefon; Rechnungsadresse | Lieferadresse with identical rows. Its size never changes: the company name is always shown and disabled for Privat and the delivery address is always shown, disabled until „Lieferadresse weicht ab“ (in its legend) is ticked. It fits 1280×900 without scrolling; below 56rem it stacks. The address block of this form shows „Straße“ and „Hausnummer“ as two required inputs (`houseNumber` option of `address-fields.js`), joined with one space into `street`; editing splits the stored value at the first word starting with a digit, so an imperfect split still saves the same text. The API and all other forms keep one field (postal-address delta). Initial focus moves from last name to the customer type (first field); the spec's focus requirement is adjusted implicitly by the field order, the accessible name stays.

## Risks / Trade-offs

- [Mixed country values in one column] Portal rows hold codes, shop rows and unclear legacy rows hold text. → Display helper tolerates both; 2T.b treats only `AT`/`DE` as valid zone.
- [All demo customers show „Angaben ergänzen“ on the VM] Salutation, telephone and language are not invented. → Hint only, no block; the seeder sets complete data for dev/test; VM demo data can be completed by hand before a presentation.
- [Initial focus] The existing requirement names the last-name field as initial focus. → Keep focus on the first form control (customer type) and note it in the task; adjust the scenario wording if a reviewer insists.
- [Rollback] Older image writes new customers without type and with free-text country. → Next start sets type `PRIVAT` and maps the country (D7).
- [API break] Old frontend tabs open during deploy send no new fields → 400 with German message; the partner reloads.

## Migration Plan

1. Local rehearsal: `main` JAR with demo seed in prod profile (`update`) → new JAR → restart; check types `PRIVAT`, countries `AT`, unchanged orders and totals, second start without changes.
2. Deploy; on the VM check the customer list (hint visible, ordering still possible) and creation of a company customer with delivery address.
3. Rollback: previous image; new columns are ignored.

## Open Questions

- Company: other countries than AT/DE needed? (A-09)
- Company: should the language influence mails and documents later? (A-09)
- Company: VAT-ID for company customers needed for reverse charge? (A-09)
