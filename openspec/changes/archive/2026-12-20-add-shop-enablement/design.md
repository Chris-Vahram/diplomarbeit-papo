## Context

`PartnerShopService` creates a `PartnerShop` lazily from plain GETs of partner or company (race handled with `requiringNew`). The status is computed (`ShopStatus`), never stored: release, company takedown, legal texts, partner active, enabled articles. The explore session of 19./20.12.2026 decided that the company first enables the webshop per partner (single and bulk), revoking keeps the data (option A), and that afterwards the process submit → review → publish applies (`add-shop-change-review`).

## Goals / Non-Goals

**Goals:**
- Explicit, audited enablement per partner, also in bulk for ~100 partners.
- Revocation that hides the webshop completely for the partner but keeps all data.
- No webshop UI for partners without enablement.

**Non-Goals:**
- Review/submission workflow and the statuses „In Bearbeitung“/„In Prüfung“ (→ `add-shop-change-review`).
- Company-wide defaults and permissions (→ `endkundenshop-basic-mode`).
- Roles for company staff (later phase); the actor is the login name from `CurrentActor`.

## Decisions

### 1. Enablement fields on `PartnerShop`

`enabledAt`, `enabledBy`, `revokedAt`, `revokedBy`. Enabled ⇔ record exists, `enabledAt != null` and `revokedAt == null`. Re-enabling clears `revokedAt/revokedBy`, sets new `enabledAt/enabledBy` and resets `releasedAt` to null. *Alternative:* a separate enablement history table — not needed while only the current state and last actor are shown; the audit of `add-shop-change-review` adds a general shop event log that can absorb this later.

### 2. Status order

New first check `NOT_ENABLED` (no record or revoked) before `NOT_RELEASED`. The overview query returns `NOT_ENABLED` for partners without record, so one request still covers all partners.

### 3. Re-enabling requires a new release

A revoked shop starts again as not released. This follows the decision that a shop going online after a company-side interruption always needs a full check; with `add-shop-change-review` this becomes the full review.

### 4. Bulk enablement

`POST /api/company/shops/enable` with a list of partner ids. Each partner is handled in its own transaction so one failure (e.g. concurrent enablement) does not roll back the others; identifier suggestion reuses `ShopKennung` and checks collisions within the batch. The response lists enabled and skipped partners with a German reason. Selection uses checkboxes in the partner table, „alle auswählen“ applies to the currently filtered rows only.

### 5. Partner side

`CurrentPartner`-based shop resources check enablement and answer 403. The frontend gets an `shopEnabled` flag with the partner's session data and hides the three navigation entries; the router redirects `/partner/shop*` to the dashboard. Public endpoints treat a revoked shop like an unreachable one (uniform 404).

## Risks / Trade-offs

- [Lazy creation removed: existing code paths may still call the creating getter] → Replace it with a read-only lookup and let tests cover every partner shop endpoint without enablement.
- [Bulk action on many partners at once] → Confirmation dialog states the number („12 Partnern den Webshop freischalten?“); per-partner transactions.
- [Revoked shop keeps images and inquiries indefinitely] → Acceptable for now; deletion/retention is not decided and is not invented here.

## Migration Plan

The seed creates an enabled shop for the demo partner and leaves the other demo partners not enabled.

Existing rows (VM, Hibernate `update`) were created by plain page visits before this change, not by a company decision. Enabled is therefore `enabledAt != null && revokedAt == null`, and a start-up migration (`ShopEnablementMigrationService`) sets `enabledAt = createdAt`, `enabledBy = "Umstellung"` only for rows with `releasedAt`: shops the company released stay online. Unreleased legacy rows stay not enabled with all data; a later enablement reuses the record. The migration is idempotent.

## Open Questions

None.
