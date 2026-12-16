## 1. Decisions before implementation

- [x] 1.1 Recheck Q1 on the updated branch and record Chris’s Q2–Q4 decisions and Tobias’s integration proposal. Record the reviewed revision, permitted combinations, field list, labels and UI owner in design and concrete delta scenarios. Stop if access or scope is unclear, the bug fix affects the contract or 3T integration is pending.
- [x] 1.2 Reconcile the approved scope with customer-management, customer-double-opt-in and FR-10. Check changed decisions against the independent review below. Validate strictly. No application edits before approval.

## 2. Export after approval

- [x] 2.1 Write CustomerExportResourceTest following ImportTemplateAndExportTest. Fail first on missing download. Cover 401/403, revoked company binding, conflicting tenant headers, foreign IDs, multiple local partners, duplicate and absent IDs, SHOP, OFFEN, ABGELAUFEN, legacy data and empty results. All OFFEN and ABGELAUFEN records are excluded independently of deadlines. Inspect every sheet, header, value and cell type with POI.
- [x] 2.2 Implement the company resource and scoped query in the export package per design. Assert attachment, no-store, literal text including =, +, - and @, missing values, stable order and no data in errors. Stop on any unauthorised disclosure or incomplete workbook.
- [x] 2.3 Integrate apiDownload at the agreed location. Check search and filter semantics, success, failed request and role visibility at 1280 and 390 px. Preserve all other 3T behavior.

## 3. Verification and handoff

- [x] 3.1 Run focused tests and `./mvnw package -Dquarkus.http.test-port=8091` from backend, node --check on changed JS, git diff --check and openspec validate add-customer-export --strict. Verify existing partner and article downloads. Record outcomes and volume check.
- [x] 3.2 Review the entire implementation diff once for correctness, tenant isolation, privacy and partnerportal-quality. Fix findings, repeat affected checks and final package. Update task plan and deviations, keep archival separate pending permission. No automatic publication.

## Independent plan review, 15.12.2026

- Corrected the ownership path to Kunde.ownerPartner.company. Added revoked-login and conflicting-tenant tests.
- Scheduled DOI cleanup can lag behind expiry. The export must check deadlines at selection. Added a pre-cleanup scenario and boundary tests.
- 16.12.2026 — Chris confirmed portal only, confirmed status including legacy and all 19 columns. All open and expired rows are excluded regardless of deadlines. POST carries filter matches as an additional restriction. 3T overview access stays unchanged.

## Verification, 16.12.2026

- Focused red test before endpoint (405), then `./mvnw -Dtest=CustomerExportResourceTest -Dquarkus.http.test-port=8091 test` passed (3). Expanded assertions cover all 19 fields and literal spreadsheet values. Final `./mvnw package -Dquarkus.http.test-port=8091` from backend passed (470 tests, no failures, errors or skips).
- Playwright with local Keycloak and isolated PostgreSQL at 1280 and 390 px passed company downloads, search, partner, DOI and origin filters, empty results, simulated server failure, partner visibility, overflow and previous partner/article downloads. Synthetic pagination check selected 42 eligible rows out of 45 across three pages.
- A local export of 1,000 synthetic customers returned 1,000 rows and 19 headers without formulas. Independent review found no blocking issue. This measurement preceded the switch to SXSSFWorkbook. Concurrent large exports were not load-tested.
- Checked all three changed JS modules with node --check, git diff --check and strict OpenSpec validation. No schema change or deployment.

## Independent implementation review, 16.12.2026

- [x] Reproduced numeric ID coercion. Reject non-integer JSON tokens before querying. Added regression tests and checked all headers.
- [x] Keep the export disabled during reloads and pending downloads. Reject 204, HTML and empty Excel bodies. Playwright checked error handling, previous downloads, filters and both viewport widths. Pagination selected 42 matching rows out of 45.
- [x] Switched to SXSSFWorkbook to limit rows in memory. The first sandboxed JVM aborted with exit 134. The same package command outside the sandbox passed all 474 tests in the combined workspace. All four customer export tests passed. No simultaneous large-export load test.
