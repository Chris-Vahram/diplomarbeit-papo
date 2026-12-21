## 1. Essential decisions and examples

- [ ] 1.1 Chris and Tobias agree service key, producer, snapshot fields, eligibility interface and deduplicated handoff. Write examples for self-instruction, replacement, two devices, set, discounted own purchase and return.
- [ ] 1.2 Record Q8, P2, P4 and proof/mail decisions in A-12. Review the status transition table, eligibility timing and access rules independently. Keep unsettled paths disabled.

## 2. Essential implementation for the pilot and after remaining decisions

- [x] 2.1 Implement and verify the internal persisted case, assignment history, entitlement checks and synthetic confirmation with idempotent handoff for standalone articles with quantity one. Test company-controlled replacement, tenant isolation and competing requests.
- [ ] 2.2 Connect 4C eligibility and the agreed order source. Verify missing historical facts and exclusion handling without inferring current catalog data.
- [ ] 2.3 Implement company assignment, partner acceptance and proof with server-side permissions. Test cross-partner denial, invalid files, stale confirmation and reassignment.
- [ ] 2.4 Add durable customer notification and retries under existing mail redirection. Test delivery failure, retry and no customer response.
- [ ] 2.5 Verify the handoff with Tobias using a test consumer. Resolve P3 before real integration. Actual bonus posting remains separate.

## 3. Essential verification

- [ ] 3.1 Check company and partner flows at 1280 and 390 px. Test duplicate submission and access after reassignment.
- [ ] 3.2 Rehearse PostgreSQL upgrade and rollback, review final diff, run backend package on test port 8091, JS syntax, whitespace and strict validation. Update A-12 and archive only completed scope.

Optional later work: customer acknowledgement link after agreement on wording and access.

## Independent plan review, 17.12.2026

The 4C B1 tasks cover both flags and legacy unknown values. P4 now distinguishes an individual from a shared account. Added a direct access scenario for an unrelated partner in the same company.

## Local pilot verification, 18.12.2026

- `CustomerInstructionServiceTest` verifies eligible seller, company replacement, unchanged
  service key, duplicate source events, exclusion/unsupported snapshots, tenant and stale-revision
  denial, loss of eligibility, duplicate confirmation and concurrent replacement versus confirmation.
- `./mvnw -Dtest=CustomerInstructionServiceTest,PartnerTrainingResourceTest -Dquarkus.http.test-port=8091 test`
  passed 16 tests before the confirmation extension. Final `./mvnw package -Dquarkus.http.test-port=8091`
  passed 490 tests with no failures, errors or skips, including seven new pilot tests and the local
  unrelated proof-parallel regression test.
- Independent review of scoping, persistence and confirmation updated input validation, transactional
  handling and the replacement-versus-confirmation race test.
- PostgreSQL rehearsal from packaged B2 c2ea82d to the pilot package, rollback and reapply. Synthetic
  case, assignment history and confirmation stayed stored. No schema writes to production.
- Strict OpenSpec validation and whitespace check passed. The internal pilot has no browser entry point.
  The agreed order producer, real proof/identity, notification and Tobias' consumer remain open.

## 4. Pilot handoff, 20.12.2026

Independent review identified eligible substitutes, actor changes on retries and replay after correction as risks.
- [x] 4.1 Recheck candidates under lock before explicit closure.
- [x] 4.2 Expose a durable result and one separate correction, blocking replay after correction.
- [x] 4.3 Verify races, tenancy, upgrade and rollback. Keep real postings disabled.

Final review: check the assigned partner before disclosing correction state and reject embedded
NUL characters in reasons before persistence. Both findings have regression tests.

- Final package including #109: `./mvnw package -Dquarkus.http.test-port=8091`, 536 tests,
  zero failures, errors or skips. Strict validation and whitespace check passed.
- Local PostgreSQL 18 rehearsal with synthetic data (20.12.2026): a3b2cb8 → e84f7cf →
  a3b2cb8 → e84f7cf. Case, assignment, confirmation and all four correction fields survived.
  The old binary does not enforce the correction guard. Keep consumers offline during rollback.
- No UI or real commission consumer is connected. Task 2.5 remains open.

## 5. Change A – Aufteilung von 2.2, 21.12.2026

- [x] 5.1 Bestelldaten und Grenzen des Piloten prüfen. Plan in design.md festhalten.
- [ ] 5.2 Mit Tobias Herkunft der Kennung und Bestellwege, mit der Firma Q8 und Sonderfälle klären.
- [ ] 5.3 Nach Implementierungsfreigabe gespeicherte Testpositionen lesend prüfen. Mandanten- und Ausschlusstests aus design.md ergänzen.
- [ ] 5.4 Getrennte Kennungen und Wiederholbarkeit mit Kollisions- und Paralleltest absichern. Bei Schemaänderung Upgrade und Rollback prüfen.
- [ ] 5.5 Erst nach Freigabe den Auslöser anbinden und die 4C-Berechtigungsprüfung einschließlich Berechtigungsverlust und Ersatz nach P2 testen. 2.2 bis dahin offen lassen.
