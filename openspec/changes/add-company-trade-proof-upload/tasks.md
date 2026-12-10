## 1. Backend

- [ ] 1.1 `PartnerTradeProofSource` enum, nullable `uploaded_by` column, DTO field `uploadedBy` (null → `PARTNER`).
- [ ] 1.2 `PartnerTradeProofService.replace` with uploader and version guard (D1, D2); partner path unchanged.
- [ ] 1.3 Company `POST /api/company/partners/{partnerId}/trade-proof` multipart; shared parsing helper (D5).
- [ ] 1.4 Tests: first upload, replacement, stale version 409, invalid file keeps proof, other company 404, inactive partner, partner role 403, partner sees `COMPANY`, legacy null → `PARTNER`.

## 2. Frontend

- [ ] 2.1 Company proof dialog with upload/replace form and uploader/date metadata (D6).
- [ ] 2.2 Partner profile status text shows company upload.
- [ ] 2.3 Browser check 1280 px and 390 px with `company-demo` and `partner-demo`.

## 3. Release

- [ ] 3.1 Rehearsal (Migration Plan 1) on local PostgreSQL; record result here.
- [ ] 3.2 `docs/DEPLOYMENT.md` rollback note; deviation list checked; spec validated.
