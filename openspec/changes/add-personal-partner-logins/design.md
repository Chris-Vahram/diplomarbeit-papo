## Context

`PartnerLogin` binds an OIDC subject to a partner and allows several per partner. `InstructionProof` stores a typed `performedBy` and the login name. Decisions by Chris on 22.12.2026; the company decides P4 for real operation.

| Topic | Decision |
|---|---|
| Personal login required? | Preferred. The shared login still works and is marked „Person nicht nachgewiesen“. |
| Confirming for a colleague | Not possible with a personal login; the name comes from the login. |
| Who creates logins | Operator creates the Keycloak user, company links it and enters the name. |
| Shared login | The company removes it per partner once everyone has an own login. A final date is set before real operation. |
| Changing a name | Company only. Confirmed instructions keep the old name. |
| Another person takes over | New login. Changing the name is for typos and name changes; the dialog says so. |
| Name on a removed login | Kept for now. The company is asked for a period. |
| Who sees the marker | Company (also in its mail) and partner. The customer mail shows only the name. |
| Confirmation text | Personal: „Ich bestätige, dass ich die Einschulung beim Endkunden durchgeführt habe.“ Shared: text as today. |

## Goals / Non-Goals

Show which personal login confirmed an instruction. Not included: proof that this person was on site, audit log, roles, invitations, company logins, attribution of sales (B-09).

## Decisions

1. `partner_login.person_name` (120, nullable). Null means shared login. Existing bindings are not guessed or filled.
2. Link, change, revoke and reactivate load the login row with a write lock. Without it a parallel rename would write back an old `revoked_at` and restore access. Reactivation takes the submitted name; empty means shared. A revoked login cannot be renamed (409).
3. The partner detail returns the name of the calling login. The form shows it and sends it back. If it no longer matches the login, the confirmation returns 409 and stores nothing, so nobody is stored without having seen the own name.
4. Confirm and accept re-read the own login under a shared lock at the start and check the revocation there, because the request may wait for the company lock.
5. `instruction_proof` gets `confirmed_by_subject` and `personal_login`, both nullable. Older rows count as shared; nothing is backfilled. The subject never leaves the server.
6. Replay check by the stored kind: personal compares the subject and the form without the name, so a rename between two tries is harmless; shared and older rows keep the key of today. A second person gets 409.
7. `PUT /api/company/partners/{partnerId}/logins/{loginId}` with `{personName}`; empty turns it into a shared login. Partner and company are checked as for revocation.
8. The dialog lists the name first, the Keycloak id second, and marks logins without a name as „Gemeinsamer Login“. Removing the shared login uses the existing revocation.
9. Acceptance keeps storing the login name only. A colleague may accept and another person may perform.

## Risks / Trade-offs

- [A personal login can be passed on] → it proves the account, not the presence. The case says „Mit persönlichem Login bestätigt“, never „Identität geprüft“.
- [Company enters a wrong name] → correction possible, old confirmations unchanged.
- [Shared login removed too early] → people without an own login are locked out. The dialog warns when the last login of a partner is removed.
- [Reactivating a login clears its revocation record today] → unchanged here, belongs to the audit change.

## Migration Plan

Hibernate `update` adds nullable columns. The previous version ignores them; no SQL for rollback. Confirmations made with a personal login stay readable by the old version because `performed_by` is still filled.

## Open Questions

- P4, the final date for shared logins and how long names of removed logins stay: company, before real operation.
- Order of archiving: `add-customer-instruction-process` still requires a typed name for every confirmation. Archive it first, then turn that rule into a MODIFIED requirement here.
