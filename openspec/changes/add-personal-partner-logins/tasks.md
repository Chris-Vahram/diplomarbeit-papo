## 1. Planning

- [x] 1.1 Record the decisions by Chris of 22.12.2026.
- [x] 1.2 Independent plan review; work in the findings.
  - 22.12.2026, Opus 5.6 in a separate context, read-only: three blockers (rename undoing a revocation, wrong person stored, reactivation keeping the old name) and six further findings worked into design and specs. Chris answered three questions.

## 2. Backend

- [ ] 2.1 Person name on `PartnerLogin`: link, change, list; tests for validation, tenant isolation (also another partner of the same company), partner role, shared logins, reactivation and rename against revocation.
- [ ] 2.2 Confirmation takes the person from the login; checks under lock, replay by stored kind, marker and mails; tests for both kinds, a second person, name changes while the form is open and between retries, removed logins, older rows, and that the subject appears in no response, mail or log.

## 3. Frontend

- [ ] 3.1 Dialog „Logins“: name field, change, shared marker, warning before removing the last login.
- [ ] 3.2 Partner form without name input for personal logins; marker for company and partner.

## 4. Completion

- [ ] 4.1 Second personal demo login for development and test, so both kinds can be tried locally.
- [ ] 4.2 Full tests, package, browser at 1280 and 390 px, PostgreSQL upgrade and rollback, diff and security review.
- [ ] 4.3 Update `docs/DATA_MODEL.md`, `docs/SETUP.md`, A-12 and the checklist before real data (final date for shared logins).
