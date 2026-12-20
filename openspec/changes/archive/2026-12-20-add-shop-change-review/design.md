## Context

After `unify-shop-publication` a shop has a draft (rows `ShopPage`/`ShopTheme`) and immutable snapshots `LIVE`/`PREVIOUS` in `ShopSnapshot`. After `add-shop-enablement` the company enables shops per partner; release is still a company action without content check. The explore session of 19./20.12.2026 decided: whole shop as review unit, mixed changes wait as a whole, three states for the partner (draft, submitted, live), replacement and withdrawal, full review on first release and after takedown, before/after as switch instead of side by side, change list, audit, reminders in working days (Mon–Fri plus Austrian holidays), deadline from the first submission, recipients as entered addresses (company roles come later).

## Goals / Non-Goals

**Goals:**
- One diff engine that decides the review requirement, produces the change list and marks sections.
- Review flow without blocking the partner's draft.
- Fail-safe classification: anything not explicitly free requires review.
- Reminders that keep reviews from lying around.

**Non-Goals:**
- The permission matrix, presets and defaults (→ `endkundenshop-basic-mode`); this change only consumes „point → mode“.
- Editing a submission by the company, partial approval, comments threads.
- Roles/recipient selection by role; mail to partners about the decision (the portal shows it).

## Decisions

### 1. Submission as third snapshot kind

`ShopSnapshot.kind` gains `SUBMITTED` (max. one per shop). Approval in one transaction: delete PREVIOUS, LIVE → PREVIOUS, SUBMITTED → LIVE, set `releasedAt`/clear takedown for full reviews. Rejection and withdrawal delete SUBMITTED. A `ShopReviewCycle` row (shop, `firstSubmittedAt`, `lastSubmittedAt`, `fullReview`, `settingsRevisionAtSubmit`, `lastRemindedOn`, `closedAt`, `outcome`, `reason`) carries deadline and outcome; replacement updates `lastSubmittedAt` only.

*Alternative:* a submitted flag on the draft (two states only) — rejected because the partner must keep working during review.

### 2. Diff engine on the server

`ShopDiff.compute(base, target)` over normalised snapshot JSON yields entries `{area, pageId, blockId?, field?, kind (added|removed|changed|moved), label}`. Areas: page added/removed, page metadata (menu name, segment, order, online, SEO), block added/removed/moved, block field changed, theme field changed. Blocks are matched by their existing UUID, so moves and edits are distinguished reliably. Labels are German and built from the block schema labels. The same entries are returned to the builder (pre-submit list), the review view (list + marking by `blockId`) and stored as text with a rejection.

### 3. Classification hook

A `ShopPermissionPolicy` interface maps an entry to a permission point and a mode (`COMPANY|REVIEW|FREE`). In this change the only implementation maps every entry to no point → review required. `endkundenshop-basic-mode` replaces it with the configured matrix. Until then every change of a released shop is reviewed — the safe interim state.

### 4. Publish endpoint decides

`POST /api/partner/shop/publish` keeps its contract and returns either `{result: "published"}` or `{result: "submitted", reviewId}`. `GET /api/partner/shop/publish-preview` returns the diff and the expected result for the button label and the dialog. Withdrawal: `POST /api/partner/shop/submission/withdraw`.

### 5. Review view

Reuses the shop renderer like the demo viewer: one iframe/stage at computer or phone width with a toggle „Vorher | Nachher“. Page and scroll position are kept as relative position per page. Marking is a CSS outline on `[data-block-id]` in the rendered target. Company endpoints: list, detail (both snapshots + diff), approve, reject; all scoped by `CurrentCompany`.

### 6. Settings and reminders

`ShopSettings` (one row per company; reminder fields, recipients as validated list, `revision`, `updatedAt/By`). `revision` increments on every save; the review view compares it with `settingsRevisionAtSubmit` for the hint. `WorkingDays` utility with the Austrian holiday list and Easter computation (Gauss/Meeus), unit-tested over several years. `ShopReviewReminderJob` (`@Scheduled`, hourly, acts once per working day after 07:00 Europe/Vienna) collects overdue cycles per company and enqueues one mail through the existing outbox pattern of the mail module.

### 7. Audit

`ShopReviewEvent` (shop, type, actor from `CurrentActor`, time, reason). Append-only, no update/delete endpoints; shown in the „Webshop“ dialog.

## Risks / Trade-offs

- [Interim policy reviews every change until the basic mode exists] → Acceptable: demo data only; the two changes are planned back to back.
- [Diff labels for complex moves can be noisy] → Moves are reported once per block; field changes only for schema fields.
- [Company approves an old submission after settings changed] → Hint in the view; the live render resolves locked values anyway (basic mode).
- [Reminder job runs on several instances] → Single VM today; `lastRemindedOn` per cycle makes sending idempotent per day.
- [Legal gate blocks approval in production] → Clear message in the review view, same text as today.

## Migration Plan

Demo data only; seed creates one shop with an open full review, one online shop with an open change and one rejected cycle. No migration.

## Open Questions

None.
