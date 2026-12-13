## 1. Backend

- [ ] 1.1 `ImportField` description and example; texts for all partner and article fields (D1).
- [ ] 1.2 XLSX template service and routes (D2, D7), text-formatted data columns; tests: sheets, headers, no data rows, filled row with `000123` committed through the real endpoint, partner role.
- [ ] 1.3 Partner and article CSV export (D3, D7); tests: columns, format, tenant isolation, partner role.
- [ ] 1.4 Import: RFC 4180 parser, apostrophe stripping, net/gross guard (D4–D6); download-to-commit round-trip tests for partner (backslash, quote, semicolon, line break, umlauts, `+43`) and article (four-decimal net AT/DE), gross selection rejected.

## 2. Frontend

- [ ] 2.1 Import page „Musterdatei herunterladen“; partner and article management „Export (CSV)“.
- [ ] 2.2 Browser check 1280 px and 390 px with `company-demo`.

## 3. Release

- [ ] 3.1 Task plan: 3C split into 3C.1 (this) and 3C.2 (end customers after 2T).
