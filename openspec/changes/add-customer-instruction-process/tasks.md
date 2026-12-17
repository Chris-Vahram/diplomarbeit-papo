## 1. Essential decisions and examples

- [ ] 1.1 Chris and Tobias agree service key, producer, snapshot fields, eligibility interface and deduplicated handoff. Write examples for self-instruction, replacement, two devices, set, discounted own purchase and return.
- [ ] 1.2 Record Q8, P2, P4 and proof/mail decisions in A-12. Review the status transition table, eligibility timing and access rules independently. Keep unsettled paths disabled.

## 2. Essential implementation after decisions

- [ ] 2.1 Write failing tests for assignment, transitions, tenant isolation, duplicate order events and concurrent reassignment. Implement the case model and service with synthetic orders for standalone articles with quantity one. Test company-controlled replacement.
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
