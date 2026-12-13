## Context

Imports are defined by `ImportDefinition.fields()` (`ImportField(key, label, required, aliases)`); the mapping step suggests columns by label/alias. `ImportedFileParser` reads CSV or the first XLSX sheet. Article prices are net by default; the import screen can switch to gross (`priceType`). `CsvExportService` writes `;`-separated UTF-8 with BOM, decimal comma, formula neutralization and company scoping.

## Decisions

### D1 Description lives on the field
`ImportField` gets `description` and `example`. Template, mapping screen (later) and documentation read the same text, so the template cannot drift from validation. Descriptions name allowed values exactly as the parser accepts them (e.g. Anrede HERR/FRAU/DIVERS, Steuerart UID/STEUERNUMMER, Produktgruppe A–E, Steuersatz AT 20/13/10/0, DE 19/7/0).

### D2 XLSX template, data sheet first
Sheet 1 „Daten“: header row with the field labels, no example row (an example row would be imported as a real record if the user forgets to delete it). Sheet 2 „Spalten“: Spalte, Pflicht (ja/nein), Beschreibung, Beispiel. The parser reads sheet 1, so the filled template imports without mapping changes. XLSX instead of CSV because a CSV cannot carry the description without breaking the import. Header cells bold, column widths set; no formulas.

### D3 Export = import format
Headers are the import labels in field order; values use the import format: net prices with up to four decimals and decimal comma, tax rates as numbers, booleans `ja`/`nein`, Anrede/Steuerart as accepted codes, Fachbereich code, category name. Free text goes through the existing formula neutralization; such a value starts with `'` and would be imported with it. Accepted: only names starting with = + - @ are affected.

### D4 Routes and scoping
Template: `GET /api/company/import/partners/template`, `GET /api/company/import/products/template` (company role, `Content-Disposition: attachment`). Export: `GET /api/company/partners/export`, `GET /api/company/products/export` (company role, own company only, ordered by partner number / article number). Downloads use the existing `apiDownload` helper.

## Risks / Trade-offs

- [Prices exported net, user imports with „Bruttopreise“ selected] → template description and import screen hint say: Preis = Nettopreis, unless „Bruttopreise“ is chosen.
- [Re-import of an export creates nothing because numbers exist] → intended (create-only import); description says so.
- [Large exports] → ~100 partners and a few hundred articles; in-memory generation is fine.

## Migration Plan

No schema change; deploy and check both downloads per company on the VM.

## Open Questions

- Q1 BMD export format/field mapping (point 13 "Feldabgleich mit BMD später klären") — waits for BMD sample data.
