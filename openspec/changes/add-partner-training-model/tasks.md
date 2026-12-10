## 1. Backend

- [ ] 1.1 `Product.qualifiesOwnership` with validation (D4); article DTO/request/form fields; tests.
- [ ] 1.2 `PartnerTraining` entity, record/delete with invariant (D2); sub-object lookup by id + partner + company; tests incl. Jan/Jun/Mar case, foreign event ids, tenant isolation, partner role.
- [ ] 1.3 Training state derivation with injectable clock (D3); tests for `KEINE`, `GRUNDSCHULUNG`, `AKTUELL`, 365-day boundary.
- [ ] 1.4 `PartnerOwnership` entity with stored Fachbereich, partial unique index, date rules, lock order partner → article with re-check (D5); tests incl. concurrent second active record, parallel flag removal, end twice, foreign ownership ids.
- [ ] 1.5 Entitlement matrix endpoint (D6, D7); tests for all §11.3 combinations, inactive partner, inactive Fachbereich, future start.
- [ ] 1.6 Demo seeder: Fachbereiche MF/R/SP/V and sample trainings for dev/demo only.

## 2. Frontend

- [ ] 2.1 Article form checkbox "Qualifizierende Ware".
- [ ] 2.2 Partner dialog "Schulungen" with matrix, forms and session isolation (D8).
- [ ] 2.3 Browser check 1280 px and 390 px with `company-demo`.

## 3. Release

- [ ] 3.1 Rehearsal main JAR ↔ new JAR on local PostgreSQL; record result here.
- [ ] 3.2 Deviation list (Einschulungsvorgang deferred to 4C.2, open questions Q1–Q10) and FSD/plan sync.
