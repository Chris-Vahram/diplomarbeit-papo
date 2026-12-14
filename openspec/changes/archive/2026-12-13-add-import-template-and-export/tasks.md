## 1. Backend

- [x] 1.1 `ImportField` description and example; texts for all partner and article fields (D1).
- [x] 1.2 XLSX template service and routes (D2, D7), text-formatted data columns; tests: sheets, headers, no data rows, filled row with `000123` committed through the real endpoint, partner role.
- [x] 1.3 Partner and article XLSX export (D3, D7); tests: columns, format, tenant isolation, partner role.
- [x] 1.4 Import: net/gross guard (D4), image binding (D5); download-to-commit round-trip tests for partner (backslash, quote, semicolon, umlauts, `+43`, PLZ `0420`) and article (four-decimal net AT/DE, leading zeros, `=` text), gross selection rejected.
- [x] 1.5 Codex code review (13.12.2026) eingearbeitet: Export als XLSX mit Textzellen statt CSV (Excel verliert sonst führende Nullen und den Formelschutz), dadurch Apostroph-Entfernung und RFC-4180-Umstellung des CSV-Imports zurückgenommen (keine Änderung bestehender CSV-Importe); interne Bildverweise werden beim Import verknüpft.

## 2. Frontend

- [x] 2.1 Import page „Musterdatei herunterladen“; partner and article management „Export (Excel)“.
- [x] 2.2 Browser check 1280 px and 390 px with `company-demo`.
  Ergebnis 13.12.2026: „Export (Excel)“ in Partner- und Artikelverwaltung und „Musterdatei herunterladen“ (Partner/Artikel)
  liefern `PAPO-Partner.xlsx`, `PAPO-Artikel.xlsx`, `PAPO-Importvorlage-*.xlsx`; kein horizontaler Überlauf bei 390 px.
  Export geprüft: Kopfzeile mit „Nettopreis AT/DE“, Netto mit 4 Nachkommastellen, `001001` erhalten.

## 3. Release

- [x] 3.1 Task plan: 3C split into 3C.1 (this) and 3C.2 (end customers after 2T).
