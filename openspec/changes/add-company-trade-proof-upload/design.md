## Context

`add-partner-trade-proof` (archived 2026-09-16) defines exactly one current proof per partner, uploaded by the partner and reviewed by the company with a version check. Point 12 of the company feedback asks that the company can upload proofs itself and assign them to a partner. Company partner endpoints are tenant-scoped through `PartnerService.findOrThrow` (partner of the current company only).

## Goals / Non-Goals

**Goals:** company uploads/replaces the current proof of its own partner; same validation and atomic replacement; uploader visible; no silent overwrite of a concurrent partner upload.

**Non-Goals:** multiple documents, document types, history, auto-acceptance, changes to `Partner.active`.

## Decisions

### D1 One service path for both uploaders
`PartnerTradeProofService.replace` gets the uploader (`PartnerTradeProofSource`) and an optional expected version. Partner path: active check as today, no version guard (the partner replaces its own proof). Company path: no active check, version guard. Validation, filename sanitising, pessimistic lock on the partner row and the reset to `PENDING` stay shared. Alternative (separate service method) rejected: duplicates the replace logic.

### D2 Version guard for company uploads
Multipart field `expectedVersion` is required: `NONE` means "no proof exists", otherwise it must equal the current version. Missing or blank → 400. Mismatch (including `NONE` while a proof exists) → 409 „Der Nachweis wurde inzwischen geändert. Bitte erneut laden.“ The check runs after the pessimistic partner row lock that every replace takes, so a partner first upload and two company writers with the same version serialize; the loser gets 409. The company dialog sends the version it loaded.

### D3 Uploader bound to the version (Codex plan review)
Column `partner_trade_proof.company_upload_version` varchar(36), nullable. A company upload stores the new version UUID there; a partner upload sets it to `null`. The DTO shows `uploadedBy = COMPANY` only while `company_upload_version` equals the current `version`, otherwise `PARTNER`. Existing proofs have `null` → `PARTNER`. An old image that replaces the proof writes a new UUID and leaves the column untouched, so after re-upgrade the mismatch shows `PARTNER` correctly — no false attribution after rollback. No migration service needed. Alternative (enum column `uploaded_by`) rejected: stale after rollback.

### D4 Status after a company upload
`PENDING`, like every new proof; the company accepts it with the existing review form in the same dialog. Keeps one review path and one audit point (`reviewedAt`).

### D5 Multipart parsing shared
The register-type parsing and the size check move into a package-private helper used by both resources (today in `PartnerTradeProofResource`).

### D6 Version-pinned download (Codex plan review)
The company download accepts an optional query parameter `version`; if given and it differs from the current version → 409. The dialog downloads with the version pinned in the review form, so the reviewed bytes always match the reviewed version.

### D7 Frontend
Company proof dialog: upload form (register fields from `trade-register-fields.js`, file input, button „Nachweis hochladen“ / „Nachweis ersetzen“) below the metadata, also shown when no proof exists; metadata adds „Hochgeladen von: Partner/Firma“ and the upload date. After upload the dialog reloads (review form appears for the new version) and the list refreshes. Dialog session isolation (Codex plan review): every `openProof` starts a new session number, resets file and register fields, disables upload until the load for that session succeeded, and ignores responses of older sessions — a file chosen for partner A can never be sent for partner B. Partner profile status text adds „(von der Firma hochgeladen)“.

## Risks / Trade-offs

- [Company replaces a proof the partner just uploaded] → D2 rejects stale uploads.
- [Partner later replaces a company upload] → allowed, same as today; the partner owns the current-document slot. Visible through `uploadedBy`.
- [Rollback] → old image ignores `company_upload_version`; company proofs stay valid proofs. A partner replacement under the old image gets a new UUID, so D3 shows `PARTNER` after re-upgrade.
- [Wrong partner in the dialog] → D7 session isolation; browser check with close and reopen.

## Migration Plan

1. Pre-merge rehearsal on local PostgreSQL (prod schema `update`): `main` JAR with a partner proof → new JAR adds `company_upload_version`, existing proof reads `PARTNER`, company upload for a second partner reads `COMPANY` → restart without errors → `main` JAR starts, downloads the company proof, partner replaces that company proof → new JAR again: replaced proof reads `PARTNER`, untouched company proof still `COMPANY`.
2. Deploy: Hibernate adds the column. Verify: existing proofs unchanged, partner list status unchanged.
3. Rollback: previous image, no SQL needed.

## Open Questions

- Q1 „Gewerbescheine und andere Nachweise“: does the company need several documents per partner (e.g. licence plus register extract) or document types? This change keeps one current proof. Needs company answer.
- Q2 Should a company upload be accepted immediately instead of pending (D4)?
