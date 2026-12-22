## 1. Planning

- [x] 1.1 Record the decisions by Chris of 22.12.2026.
- [x] 1.2 Independent plan review; work in the findings.
  - 22.12.2026, Opus 5.6 in a separate context, read-only: three blockers (rename undoing a revocation, wrong person stored, reactivation keeping the old name) and six further findings worked into design and specs. Chris answered three questions.

## 2. Backend

- [x] 2.1 Person name on `PartnerLogin`: link, change, list; tests for validation, tenant isolation (also another partner of the same company), partner role, shared logins, reactivation and rename against revocation.
- [x] 2.2 Confirmation takes the person from the login; checks under lock, replay by stored kind, marker and mails; tests for both kinds, a second person, name changes while the form is open and between retries, removed logins, older rows, and that the subject appears in no response, mail or log.

## 3. Frontend

- [x] 3.1 Dialog „Logins“: name field, change, shared marker, warning before removing the last login.
- [x] 3.2 Partner form without name input for personal logins; marker for company and partner.

## 4. Completion

- [x] 4.1 Second personal demo login for development and test, so both kinds can be tried locally.
- [x] 4.2 Full tests, package, browser at 1280 and 390 px, PostgreSQL upgrade and rollback, diff and security review.
- [x] 4.3 Update `docs/DATA_MODEL.md`, `docs/SETUP.md`, A-12 and the checklist before real data (final date for shared logins).

## Verification, 22.12.2026

- 658 backend tests without failures on the final backend state (JDK 21, two halves with 334 and 324). New: `PersonalLoginInstructionTest` (8), three cases in `PartnerLoginTest`. Race tests wait for a real lock in PostgreSQL instead of a fixed time. Package build successful.
- Diff and security review (Opus 5.6, separate context, read-only): no security blocker. Fixed: rename forms were always visible, a personal request could be answered with a colleague's typed confirmation, timing-dependent tests. The review ran before these fixes.
- Browser (Chromium, 1280 and 390 px, real local test orders): dialog, rename, warning before the last login, personal and shared form, name changed or removed while the form is open, company view, escaping. The final hint text was added afterwards and only checked for syntax.
- PostgreSQL 16, packaged builds before and after on a separate database, forward, back and forward again: names, proof data and a revocation written by the old build stay. All instruction routes answer 404 in normal mode.
- Chris decided on 22.12.2026: a clear hint against function names such as „Büro“, no technical check.
