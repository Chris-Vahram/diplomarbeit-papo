## Why

The reference company must be able to upload a partner's trade licence or other proof itself and assign it to that partner, for example when the partner sends it by e-mail or the partner upload fails (test and change list 03.11.2026, point 12). Today the company can only view, download and review a proof the partner uploaded (`CompanyPartnerTradeProofResource`). Task 2C.2 of the task plan.

## What Changes

- New company endpoint `POST /api/company/partners/{partnerId}/trade-proof` (multipart): the company uploads or replaces the one current proof of a partner of its own company, with the same register identifier and file rules as the partner upload.
- The upload carries the version the company saw (`expectedVersion`, empty = no proof yet); a mismatch is rejected with 409 so a concurrent partner upload is never overwritten unseen.
- The company may upload for an inactive partner (the partner upload stays blocked for inactive partners).
- The proof records who uploaded it (`uploadedBy`: `PARTNER` or `COMPANY`); company dialog and partner profile show it.
- After a company upload the proof is pending like any new proof; the company reviews it with the existing review form.
- Company partner dialog „Nachweis“ gets an upload/replace form; the partner profile shows „von der Firma hochgeladen“.

Not in this change: several documents per partner or document types (the current-document-only rule from `add-partner-trade-proof` stays), automatic acceptance of company uploads, history, OCR, retention rules.

## Capabilities

### Modified Capabilities

- `partner-trade-proof`: company upload and assignment, uploader recorded, version guard.

## Impact

- Backend: `PartnerTradeProof` (nullable column `uploaded_by`), new enum `PartnerTradeProofSource`, `PartnerTradeProofService.replace`, `PartnerTradeProofDto`, `CompanyPartnerTradeProofResource`, shared multipart parsing in `PartnerTradeProofResource`.
- Frontend: `company-partner-list-page.js` (proof dialog), `partner-profile-page.js` (status text).
- Schema: one nullable column; rows without value count as partner uploads. Old versions ignore the column (rollback without SQL).
