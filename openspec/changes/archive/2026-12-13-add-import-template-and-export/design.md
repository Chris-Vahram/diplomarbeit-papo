## Context

Imports are defined by `ImportDefinition.fields()` (`ImportField(key, label, required, aliases)`); the mapping step suggests columns by label/alias. `ImportedFileParser` reads CSV or the first XLSX sheet. Article prices are net by default; the import screen can switch to gross (`priceType`). `CsvExportService` writes `;`-separated UTF-8 with BOM, decimal comma, formula neutralization and company scoping.

## Decisions

### D1 Description lives on the field
`ImportField` gets `description` and `example`. Template, mapping screen (later) and documentation read the same text, so the template cannot drift from validation. Descriptions name allowed values exactly as the parser accepts them (e.g. Anrede HERR/FRAU/DIVERS, Steuerart UID/STEUERNUMMER, Produktgruppe A–E, Steuersatz AT 20/13/10/0, DE 19/7/0).

### D2 XLSX template, data sheet first
Sheet 1 „Daten“: header row with the field labels, no example row (an example row would be imported as a real record if the user forgets to delete it). Sheet 2 „Spalten“: Spalte, Pflicht (ja/nein), Beschreibung, Beispiel. The parser reads sheet 1, so the filled template imports without mapping changes. XLSX instead of CSV because a CSV cannot carry the description without breaking the import. Header cells bold, column widths set; no formulas. All data columns of sheet 1 (rows 2–1000) are formatted as text (`@`), so identifiers like `000123`, postal codes and phone numbers keep leading zeros and `+` (Codex plan review).

### D3 Export as XLSX in import format (revised after Codex code review)
The export uses the same workbook as the template: sheet „Daten“ with the import labels (price columns „Nettopreis AT“ / „Nettopreis DE“, new aliases so they still map) and one row per record, sheet „Spalten“ with the descriptions. All data cells are text cells. Reasons against the first CSV plan: Excel turns `001001` from a CSV into `1001`, and a CSV saved by Excel can lose the formula protection; a text cell is never a formula and keeps leading zeros and `+43`. So no apostrophe protection and no CSV parser change are needed (both reverted). Values use the import format: net prices with their four decimals and decimal comma, numbers with decimal comma, `ja`/`nein`, Anrede/Steuerart codes, Fachbereich code, category name. The export is a complete data view; re-import stays create-only with all validation (existing numbers, missing first names of migrated partners, inactive categories/Fachbereiche are row errors).

### D4 Net price columns cannot be imported as gross
If the import is committed with „Bruttopreise“ and a mapped price column header contains „netto“, the commit is rejected with „Die Preisspalte ist als Nettopreis bezeichnet. Bitte ‚Nettopreise‘ wählen.“ Nothing is imported.

### D5 Internal image references bind the image (Codex code review)
The article import uses the same image binding as the article form (`ProductService.applyImage`): a `/product-images/{id}` of the own company also sets the image link the public shop needs. Pre-existing gap, now reachable by re-importing an export.

### D7 Routes and scoping
Template: `GET /api/company/import/partners/template`, `GET /api/company/import/products/template` (company role, `Content-Disposition: attachment`). Export: `GET /api/company/partners/export`, `GET /api/company/products/export` (company role, own company only, ordered by partner number / article number, XLSX). Downloads use the existing `apiDownload` helper.

## Risks / Trade-offs

- [Prices exported net, user imports with „Bruttopreise“ selected] → D6 rejects it.
- [Re-import of an export creates nothing because numbers exist] → intended (create-only import); rows are reported individually.
- [Large exports] → ~100 partners and a few hundred articles; in-memory generation is fine.

## Migration Plan

No schema change; deploy and check both downloads per company on the VM.

## Open Questions

- Q1 BMD export format/field mapping (point 13 "Feldabgleich mit BMD später klären") — waits for BMD sample data.
