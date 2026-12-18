## Context

§11 of the company specification defines four Fachbereiche (MF, R, SP, V), a training state per Fachbereich shown as icon (grey / coloured / coloured with crown), and the training entitlement (basic training + active qualifying goods of the same Fachbereich + active partner). §15 lists the objects Schulung (partner, Fachbereich, basic training, repetition, crown state) and Warenbesitz (partner, article, Fachbereich, status, proof). `extend-article-master` already provides the company-managed Fachbereich catalog (`SpecialistArea`, code/name/active) and the article reference to it. Partner activity is `Partner.active`. Tenancy: every company-owned row belongs to one `CompanyProfile`.

## Goals / Non-Goals

**Goals:** store trainings and ownership per partner; derive training state and entitlement exactly as §11.2/§11.3 state; company maintenance UI; data ready for 5T.1 icons and a later training process.

**Non-Goals:** Einschulungsvorgang and bonus (§11.4–11.6), partner or public views, automatic ownership from orders, hard-coded Fachbereiche.

## Decisions

### D1 Fachbereiche stay a company catalog
The four Fachbereiche are entered by the company in the existing catalog (codes MF, R, SP, V). No hard-coded enum, no seed in production; the demo seeder may create them for dev/demo. Keeps multi-company neutrality.

### D2 Training as event list
`PartnerTraining(id, company, partner, specialistArea, kind, trainedOn: LocalDate, createdAt, createdBy)`; `kind` ∈ `GRUNDSCHULUNG`, `WIEDERHOLUNG`. Events instead of flags keep history for later rules (bonus, audits) and make the crown a pure derivation. A `WIEDERHOLUNG` without an earlier or same-day `GRUNDSCHULUNG` in the same Fachbereich is rejected. Training dates must not lie in the future. Recording in an inactive Fachbereich is rejected like an article assignment (existing catalog rule); existing entries stay visible. Corrections: delete the event (company only). Invariant (assumption, Q9): every `WIEDERHOLUNG` has a `GRUNDSCHULUNG` on or before its date in the same Fachbereich — checked on recording and on deleting; a deletion that would leave a repetition without such a basic training is rejected (example: basic Jan + basic Jun + repetition Mar → deleting Jan is rejected).

### D3 Training state derivation
Per partner × Fachbereich, with `today` in Europe/Vienna:
- `KEINE`: no `GRUNDSCHULUNG`.
- `GRUNDSCHULUNG`: at least one `GRUNDSCHULUNG`, no `WIEDERHOLUNG` with `trainedOn` ≥ today − 365 days.
- `AKTUELL` (crown): at least one `GRUNDSCHULUNG` and a `WIEDERHOLUNG` with `trainedOn` ≥ today − 365 days.
Computed on read, not stored, so it changes over time without a job. Boundary (exactly 365 days) counts as within — open question Q4.

### D4 Qualifying goods flag on the article
`Product.qualifiesOwnership` (Boolean, null = unclassified and cannot qualify). Setting it requires the article to have a Fachbereich; removing the Fachbereich from a flagged article is rejected with a message. Alternative (separate table article × Fachbereich) rejected: an article has exactly one Fachbereich today.

### D5 Ownership records (revised after Codex plan review)
`PartnerOwnership(id, company, partner, product, specialistArea, status, since: LocalDate, until: LocalDate?, createdAt, createdBy, updatedAt)`; `status` ∈ `AKTIV`, `BEENDET`. §15 lists the Fachbereich on Warenbesitz, so it is stored at recording time from the article; later article changes (other Fachbereich, flag removed) do not move or end existing ownership — the matrix marks affected records for review and they cannot justify new assignment while pending. In the pilot a manual recheck can end the affected record and create a newly verified record. Q3 asks the company to confirm the rule and the method of reapproval for live use. Rules: only articles of the same company that are qualifying at recording time; `since` ≤ today; ending requires `until` with `since` ≤ `until` ≤ today; ending an already ended record → 409 (no silent date change). At most one `AKTIV` record per partner × article through the company lock. Status is derived from the end date. For the pilot the company manually verifies ownership and records a proof reference. Accepted proof types for live use remain open (Q2). No automatic creation from purchases or loans and no scheduling of start or end.

Locking: recording and ending take the existing company-row lock before checking catalog or ownership state. This serializes the active-record check with ownership and catalog writes. The pilot lists, records and ends ownership through the company API and UI. Eligibility checks the durable review marker. Confirm the accepted proof types and reapproval procedure before using real records.

### D6 Entitlement derivation
`entitled(partner, area) = partner.active ∧ area.active ∧ state(partner, area) ≠ KEINE ∧ ∃ ownership(status AKTIV, specialistArea = area, since ≤ today, ownership not pending review)`. Inactive Fachbereich → not entitled (conservative assumption, Q5); trainings and ownership stay visible. The response names the first missing condition (partner inactive, Fachbereich inactive, no basic training, no active goods). Read endpoint returns one row per active Fachbereich of the company plus any inactive one with data.

### D7 API (company only, tenant-scoped)
- `GET /api/company/partners/{id}/training` → matrix rows `{areaId, code, name, state, lastBasicTraining, lastRepetition, activeOwnerships[], entitled}` plus the event list and ownership list.
- `POST …/training/events`, `DELETE …/training/events/{eventId}`.
- `GET …/training/ownerships`, `POST …/training/ownerships`, `PUT …/training/ownerships/{ownershipId}/end`.
All lookups go through `PartnerService.findOrThrow` and company-scoped Fachbereich/article queries (foreign ids → 404). Sub-objects (`eventId`, `ownershipId`) are looked up by id AND target partner AND current company; an id of another partner of the same company or of another company → 404 without change. Training event writes lock the partner row. Ownership writes use the company-row lock described in D5.

### D8 Frontend
Partner list gets a row action "Schulungen" opening a dialog: matrix (Fachbereich, Schulungsstand, Besitz, Einschulungsberechtigt ja/nein with reason), forms "Schulung eintragen" and "Warenbesitz eintragen", lists with delete/end actions. Dialog session isolation as in the proof dialog. Article form: two independent selectors, see D9.

## Risks / Trade-offs

- Part A implements training records and status only. The company still needs to confirm the assumptions in D2 and D3. Ownership and entitlement remain pending.
- D5 proposes retaining the Fachbereich recorded at acquisition and flagging later article changes in the matrix. Q3 remains open, including the effect on entitlement.
- [Overlap with Tobias' 4T.1/5T.1] → this change exposes data only to the company; no commission, no public output.

## Migration Plan

New tables and a nullable column via Hibernate `update`; no backfill. Rollback: old image ignores them. Rehearsal with main and new JAR before merge as in earlier changes. A version predating B2 cannot store review invalidations on catalog writes. Reverify affected active ownerships after a rollback window in which catalog edits were allowed, before trusting entitlement again.

## Open Questions

Assumptions D2, D3, D5 and D6 are marked with their question; the company answer may change them before implementation.

- Q1 Which articles are qualifying goods — all articles of a Fachbereich, specific devices only, or a minimum value? (D4 assumes a per-article flag set by the company.)
- Q2 What is the "Nachweis" of ownership (§15): order reference, invoice upload, serial number? Left out.
- Q3 Should ownership keep the Fachbereich at recording time if the article is later moved?
- Q4 Does a repetition exactly 365 days ago still count for the crown? (D3 assumes yes.)
- Q5 Does an inactive Fachbereich still grant entitlement?
- Q6 Who records trainings in practice — only the company, or later also trainers/partners? (This change: company only.)
- Q7 Can ownership come from the partner's own orders (§10.2 Eigenbestellung, 4T.2) or loans (§12) automatically? Deferred.
- Q9 Order and corrections of training entries: must a repetition always follow a basic training, and how are same-day or corrected entries handled? (D2 assumes "basic on or before the repetition".)
- Q10 Do ownership dates control the status (future start, automatic end) or only document it? (D5 rejects future dates.)
- Q8 Einschulungsvorgang (§11.4–11.6): which orders trigger it, and how does it relate to Tobias' commission model? Separate change planned in parallel, with integration after agreement with 4T.1.

## D9 Article classification before ownership (17.12.2026)

§5 distinguishes ownership qualification from instruction required. Plan two nullable company-maintained fields, `qualifiesOwnership` and `requiresInstruction`. The latter describes a sale, never evidence of ownership. Use independent “Offen / Ja / Nein” selectors to preserve unknown values on legacy and imported records. No default from category, price or the other flag. A missing value cannot authorize ownership or settle the instruction question. No backfill or order side effects. The company API accepts `OFFEN`, `JA` and `NEIN` when writing. Omitted or null request fields retain the stored value. The read API returns booleans for explicit values and omits unclassified fields under the existing null serialization policy.

Scope of the first PR: company article create, read and edit, persistence, tests and review. Preserve existing specialist area assignment checks. Require a Fachbereich for qualifying goods. Whether instruction alone requires a Fachbereich for a set or component is open under Q8. Never silently clear a flag when removing the area. Protect existing classifications on unrelated edits. Keep the existing import and export formats unchanged for this increment. A newly imported row starts unclassified and the existing spreadsheet round trip cannot transfer these fields. Agree the file format separately before relying on bulk maintenance. On 18.12.2026 Chris approved separate change `extend-article-training-import-export` to preserve the three choices through optional Excel/CSV fields.

## Sequencing and decisions

- B1 implements classification only. Test all four explicit combinations with a valid Fachbereich and unknown legacy values. No dependency on commission logic. Q1 and Q8 require real examples before assigning production values.
- B2 covers ownership and entitlement. D5/D6 and their scenarios describe candidate rules. Chris confirmed the pilot rules for Q2, Q3, Q5, Q7 and Q10. A durable review marker denies entitlement after a relevant catalog change even if the change is reverted. Company approvals and real article examples remain open. Q4/Q6/Q9 concern existing training behavior.
- 4C.2 consumes entitlement. Agree order-time facts with Tobias before connecting real orders. No bonus logic in this change.
