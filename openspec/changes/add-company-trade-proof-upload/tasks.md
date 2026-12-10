## 1. Backend

- [ ] 1.1 `PartnerTradeProofSource` enum, nullable `company_upload_version` column, DTO field `uploadedBy` derived from it (D3).
- [ ] 1.2 `PartnerTradeProofService.replace` with uploader and version guard (D1, D2); partner path unchanged.
- [ ] 1.3 Company `POST /api/company/partners/{partnerId}/trade-proof` multipart; shared parsing helper (D5); version-pinned company download (D6).
- [ ] 1.4 Tests: first upload, replacement, stale version 409, missing precondition 400, empty slot taken 409, two company writers, invalid file keeps proof, other company 404 with its proof unchanged, inactive partner, partner role 403, partner sees `COMPANY`, partner replacement → `PARTNER`, legacy null → `PARTNER`, pinned download 409.

## 2. Frontend

- [ ] 2.1 Company proof dialog with upload/replace form, uploader/date metadata, session isolation and pinned download (D7).
- [ ] 2.2 Partner profile status text shows company upload.
- [ ] 2.3 Browser check 1280 px and 390 px with `company-demo` and `partner-demo`, including close and reopen for another partner.

## 3. Release

- [ ] 3.1 Rehearsal (Migration Plan 1) on local PostgreSQL; record result here.
- [ ] 3.2 `docs/DEPLOYMENT.md` rollback note; deviation list checked; spec validated.
