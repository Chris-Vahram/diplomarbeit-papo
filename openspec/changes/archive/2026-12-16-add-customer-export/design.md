## Context

Chris confirmed Q2 and Q3 on 16.12.2026. #99–101 are merged at 1fa1e48. Current master data and historical order snapshots remain separate.

## Goals / Non-Goals

Export filtered current customer records. No editing, new customer permissions, order history, import or schema changes.

## Decisions

1. Q1 and Q4. Add the action to the top right of the 3T header as proposed by Tobias. Use the existing table search and filters across all pages. At click time submit the matching customer IDs via apiDownload as JSON `{"customerIds":[1,2]}` to POST /api/company/customers/export. A request body avoids URL length limits and exposing search terms in logs. The original unfiltered GET proposal is superseded. No changes to editing or order logic.
2. Q2. IDs only narrow the result. Require company role and resolve CurrentCompany on each request. Select by Kunde.ownerPartner.company, PORTAL and BESTAETIGT, including confirmed legacy customers and inactive partners. Exclude all other states even before DOI cleanup. Matching current IDs only, once each, sorted by partner number then customer ID. An empty list returns headers only. Reject missing or malformed selection. Dedicated query avoids loading orders via listForCompany.
3. Q3. One sheet Daten, all text. Column order and labels below. Keep leading zeros and literal formula-like text. Missing values are blank, including legacy creation dates and absent delivery details. Preserve country text. Kundentyp Privat/Firma, German salutation, language DE/EN, date dd.MM.yyyy in Europe/Vienna, DOI-Status Bestätigt.

Partnernummer | Kundentyp | Firmenname | Anrede | Vorname | Nachname | E-Mail | Telefon | Rechnungsstraße und Hausnummer | Rechnungs-PLZ | Rechnungsort | Rechnungsland | Lieferstraße und Hausnummer | Liefer-PLZ | Lieferort | Lieferland | Sprache | Anlagedatum | DOI-Status

## Risks / Trade-offs

Recheck eligibility at request time even when the displayed data is stale. No sensitive fields in logs or errors. Return a complete no-store attachment or a German error. The streaming workbook uses a bounded row window and compressed temporary sheet data disposed on close. IDs, selected records and the final ZIP still consume memory. No business limit was agreed.

## Migration Plan

No migration. Revert endpoint and button together. Already saved files cannot be recalled.
