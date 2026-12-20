## Why

A partner shop speaks for the company in public. The company must therefore be able to check partner changes before they go online, and a shop must go online for the first time — or again after a takedown — only after an explicit company release of its full content (explore session 19./20.12.2026). At the same time a review that is left lying around damages the partner economically, so the company needs a clear queue and configurable reminders.

## What Changes

- The partner submits the shop draft for review („Zur Prüfung einreichen“) instead of publishing it directly whenever the change set requires review. Before submitting, the partner sees the list of changes.
- A submission is a frozen snapshot. The partner keeps editing the draft; a new submission replaces the open one; the partner can withdraw a submission.
- While a submission is open, every publication becomes a new submission, so the live shop never diverges from the basis of the review.
- First release and the release after a company takedown are always full reviews. **BREAKING** The company no longer releases a shop without a submission; release happens by approving it.
- Whether other changes need review is decided per diff entry; an entry belongs to a permission point (defined in `endkundenshop-basic-mode`) and needs review if its point is set to „mit Freigabe“ or if it belongs to no point.
- Company review view „Shop-Prüfung“: switch between before/after in one full-width preview (computer/phone), change list that jumps to and marks the changed section, approve, reject with reason (10–500 characters, visible to the partner). A hint appears if the company's shop settings changed since submission.
- Counter of open reviews in the company navigation and partner management; partner sees status and submission time.
- Audit log of submit, replace, withdraw, approve, reject and direct publication with actor and time.
- New company page „Shop-Einstellungen“ with reminder settings: on/off, after N working days, optionally repeated every M working days, recipient addresses. Working days are Monday–Friday without Austrian public holidays; the deadline counts from the first submission of an open review cycle.

## Capabilities

### New Capabilities

- `shop-change-review`: Submission, replacement, withdrawal, review requirement per diff entry, review view with change list, approval and rejection, audit log, counters.
- `shop-settings`: Company-wide settings page for all partner shops of a company; in this change the review reminders (working-day calendar, recipients, repetition).

### Modified Capabilities

- `partner-shop`: Release only by approving a submission (full review for first release and after takedown); new statuses „In Bearbeitung“, „In Prüfung“ and the pending-review marker on online and offline shops; partner status page shows submission time and rejection reason.

## Impact

- Backend `shop`: `ShopSnapshot` gains kind `SUBMITTED`; new diff service, review service and resource, audit entity, settings entity, reminder job (`quarkus-scheduler`, existing mail sender pattern); `PartnerShopService` status computation; `CompanyShopOverviewResource` counters.
- Frontend: builder publish bar (submit/withdraw/state), change-list dialog, new company pages „Shop-Prüfungen“ and „Shop-Einstellungen“, navigation counter, „Webshop“ dialog, „Mein Webshop“.
- Mail: German reminder mail without specification references; sent to configured addresses (company roles follow in a later phase).
- Depends on `unify-shop-publication` and `add-shop-enablement`; `endkundenshop-basic-mode` supplies the permission points used for the review requirement.
