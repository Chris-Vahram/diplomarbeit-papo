## Context

Imports are defined by `ImportDefinition.fields()` (`ImportField(key, label, required, aliases)`); the mapping step suggests columns by label/alias. `ImportedFileParser` reads CSV or the first XLSX sheet. Article prices are net by default; the import screen can switch to gross (`priceType`). `CsvExportService` writes `;`-separated UTF-8 with BOM, decimal comma, formula neutralization and company scoping.

## Decisions

### D1 Description lives on the field
`ImportField` gets `description` and `example`. Template, mapping screen (later) and documentation read the same text, so the template cannot drift from validation. Descriptions name allowed values exactly as the parser accepts them (e.g. Anrede HERR/FRAU/DIVERS, Steuerart UID/STEUERNUMMER, Produktgruppe A–E, Steuersatz AT 20/13/10/0, DE 19/7/0).

### D2 XLSX template, data sheet first
Sheet 1 „Daten“: header row with the field labels, no example row (an example row would be imported as a real record if the user forgets to delete it). Sheet 2 „Spalten“: Spalte, Pflicht (ja/nein), Beschreibung, Beispiel. The parser reads sheet 1, so the filled template imports without mapping changes. XLSX instead of CSV because a CSV cannot carry the description without breaking the import. Header cells bold, column widths set; no formulas. All data columns of sheet 1 (rows 2–1000) are formatted as text (`@`), so identifiers like `000123`, postal codes and phone numbers keep leading zeros and `+` (Codex plan review).

### D3 Export = import format, honest about re-import
Headers are the import labels in field order, except the price columns, which are named „Nettopreis AT“ / „Nettopreis DE“ (new aliases, so they still map automatically). Values use the import format: net prices with up to four decimals and decimal comma, tax rates as numbers, booleans `ja`/`nein`, Anrede/Steuerart as accepted codes, Fachbereich code, category name. The export is a complete data view, not a promise that every row re-imports: the import stays create-only and keeps all validation (existing numbers, missing first names of migrated partners, inactive categories/Fachbereiche are reported as row errors).

### D4 CSV dialect compatible in both directions (Codex plan review)
The importer currently uses OpenCSV's default parser with backslash as escape character, so `Müller\Schütz` loses the backslash — also for files from other sources. Change the importer to RFC 4180 (quote doubling, no escape character), which is what the writer and Excel produce. Round-trip tests cover backslash, quote, semicolon, line break and umlauts through preview and commit.

### D5 Reversible formula neutralization (Codex plan review)
Every free-text export column keeps the existing protection (prefix `'` before `= + - @`), which also hits phone numbers like `+43…`. The importer strips exactly one leading `'` when the next character is one of `= + - @`, so exported values re-import unchanged. A text that really starts with `'=` loses the apostrophe; accepted and documented in the column description.

### D6 Net price columns cannot be imported as gross (Codex plan review)
If the import is committed with „Bruttopreise“ and a price column header contains „netto“, the commit is rejected with „Die Preisspalte ist als Nettopreis bezeichnet. Bitte ‚Nettopreise‘ wählen.“ Nothing is imported.

### D7 Routes and scoping
Template: `GET /api/company/import/partners/template`, `GET /api/company/import/products/template` (company role, `Content-Disposition: attachment`). Export: `GET /api/company/partners/export`, `GET /api/company/products/export` (company role, own company only, ordered by partner number / article number). Downloads use the existing `apiDownload` helper.

## Risks / Trade-offs

- [Prices exported net, user imports with „Bruttopreise“ selected] → D6 rejects it.
- [Re-import of an export creates nothing because numbers exist] → intended (create-only import); rows are reported individually.
- [RFC 4180 changes the import of files that relied on backslash escapes] → such files are not produced by Excel or BMD-like tools; backslashes are now kept as text, which is the safer behaviour.
- [Large exports] → ~100 partners and a few hundred articles; in-memory generation is fine.

## Migration Plan

No schema change; deploy and check both downloads per company on the VM.

## Open Questions

- Q1 BMD export format/field mapping (point 13 "Feldabgleich mit BMD später klären") — waits for BMD sample data.
