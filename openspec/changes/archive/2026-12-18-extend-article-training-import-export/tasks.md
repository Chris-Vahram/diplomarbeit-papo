## 1. Implementation

- [x] 1.1 Add two optional fields in the article template, import validation and persistence. Preserve existing behavior for omitted columns.
- [x] 1.2 Include both independent values in the company Excel export. Test explicit values, invalid inputs, compatibility and round trip.

## 2. Verification and release

- [x] 2.1 Focused and complete backend package tests, OpenSpec strict, whitespace, independent review and existing browser download check.
- [x] 2.2 Archive the completed change, update documentation and publish for CI.

## Verification, 18.12.2026

- 23 focused importer and workbook tests passed. Full package initially failed on the test query
  for legacy rows with a null article number. Fixed the test and added explicit Offen export and
  inactive area cases. `./mvnw package -Dquarkus.http.test-port=8091` then passed 485 tests with no
  failures, errors or skips. This local run started before the 4C.2 merge and includes the locally
  prepared proof concurrency test. CI verifies the final PR state separately.
- Playwright 1280 and 390 px: article template and company export downloaded successfully.
  Parsed both files for the exact two new header labels. No horizontal overflow.
- Independent plan/code review findings addressed. No schema change. OpenSpec strict and
  whitespace checks passed.
