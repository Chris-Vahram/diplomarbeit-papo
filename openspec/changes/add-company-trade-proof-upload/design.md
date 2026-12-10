## Context

`add-partner-trade-proof` (archived 2026-09-16) defines exactly one current proof per partner, uploaded by the partner and reviewed by the company with a version check. Point 12 of the company feedback asks that the company can upload proofs itself and assign them to a partner. Company partner endpoints are tenant-scoped through `PartnerService.findOrThrow` (partner of the current company only).

## Goals / Non-Goals

**Goals:** company uploads/replaces the current proof of its own partner; same validation and atomic replacement; uploader visible; no silent overwrite of a concurrent partner upload.

**Non-Goals:** multiple documents, document types, history, auto-acceptance, changes to `Partner.active`.

## Decisions

### D1 One service path for both uploaders
`PartnerTradeProofService.replace` gets the uploader (`PartnerTradeProofSource`) and an optional expected version. Partner path: active check as today, no version guard (the partner replaces its own proof). Company path: no active check, version guard. Validation, filename sanitising, pessimistic lock on the partner row and the reset to `PENDING` stay shared. Alternative (separate service method) rejected: duplicates the replace logic.

### D2 Version guard for company uploads
Multipart field `expectedVersion`: empty or missing means "no proof exists"; otherwise it must equal the current version. Mismatch → 409 „Der Nachweis wurde inzwischen geändert. Bitte erneut laden.“ The check runs after the partner row lock, so it is race-free with the partner upload. The company dialog sends the version it loaded.

### D3 Uploader column
`partner_trade_proof.uploaded_by` varchar(16), nullable (Hibernate `update` cannot add a NOT NULL column to filled tables). `null` is read as `PARTNER` in the DTO, because every existing proof came from a partner. Every new upload writes the value. No migration service needed.

### D4 Status after a company upload
`PENDING`, like every new proof; the company accepts it with the existing review form in the same dialog. Keeps one review path and one audit point (`reviewedAt`).

### D5 Multipart parsing shared
The register-type parsing and the size check move into a package-private helper used by both resources (today in `PartnerTradeProofResource`).

### D6 Frontend
Company proof dialog: upload form (register fields from `trade-register-fields.js`, file input, button „Nachweis hochladen“ / „Nachweis ersetzen“) below the metadata, also shown when no proof exists; metadata adds „Hochgeladen von: Partner/Firma“ and the upload date. After upload the dialog reloads (review form appears for the new version) and the list refreshes. Partner profile status text adds „(von der Firma hochgeladen)“.

## Risks / Trade-offs

- [Company replaces a proof the partner just uploaded] → D2 rejects stale uploads.
- [Partner later replaces a company upload] → allowed, same as today; the partner owns the current-document slot. Visible through `uploadedBy`.
- [Rollback] → old image ignores `uploaded_by`; proofs uploaded by the company stay valid proofs. Proofs a partner uploads under the old image keep a stale `uploaded_by` value; after re-upgrade it may show „Firma“ for a partner upload. Accepted for a rollback window; documented in `docs/DEPLOYMENT.md`.

## Migration Plan

1. Pre-merge rehearsal on local PostgreSQL (prod schema `update`): `main` JAR with a partner proof → new JAR adds `uploaded_by`, existing proof reads `PARTNER`, company upload works → restart without errors → `main` JAR starts again and reads/downloads the company proof.
2. Deploy: Hibernate adds the column. Verify: existing proofs unchanged, partner list status unchanged.
3. Rollback: previous image, no SQL needed.

## Open Questions

- Q1 „Gewerbescheine und andere Nachweise“: does the company need several documents per partner (e.g. licence plus register extract) or document types? This change keeps one current proof. Needs company answer.
- Q2 Should a company upload be accepted immediately instead of pending (D4)?
