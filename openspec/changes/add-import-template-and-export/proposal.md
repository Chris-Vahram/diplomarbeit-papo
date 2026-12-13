## Why

The reference company wants a downloadable import template with a column description and an additional data export (test and change list 03.11.2026, point 13). Today the import screen offers no template, and exports exist only for orders and commissions. Task 3C.1 of the task plan: partners and articles. The end-customer export (3C.2) waits for Tobias' end-customer fields (2T); the BMD field mapping stays open.

## What Changes

- Every import field carries a German column description and an example value (single source in the import definitions).
- New company download `GET /api/company/import/{partners|products}/template`: XLSX with sheet „Daten“ (header row only, directly importable) and sheet „Spalten“ (column, required, description, example).
- New company CSV exports `GET /api/company/partners/export` and `GET /api/company/products/export` with the import column headers and values in import format (net prices, decimal comma, ja/nein), so an export can be edited in a spreadsheet; re-import stays create-only with all validation.
- CSV import switches to RFC 4180 (no backslash escape), strips the export's formula-protection apostrophe, and rejects net-labelled price columns imported as gross.
- Import page: button „Musterdatei herunterladen“ per import type; partner and article management: button „Export (CSV)“.

Not in this change: end-customer export (3C.2), BMD field mapping, updating existing records by import (import stays create-only).

## Capabilities

### Modified Capabilities

- `data-import`: downloadable template with column descriptions.
- `data-export`: partner and article CSV export.

## Impact

- Backend: `ImportField` (+ description, example), `PartnerImportDefinition`, `ProductImportDefinition`, new `ImportTemplateService` (Apache POI, already a dependency), import resources (template route), `CsvExportService` (partner/article export), partner and product resources or a new export resource.
- Frontend: `company-import-page.js`, `company-partner-list-page.js`, `company-product-list-page.js`.
- No schema change.
