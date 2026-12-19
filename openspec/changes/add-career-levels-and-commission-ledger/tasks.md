## 0. Before implementation

- [x] 0.1 Tobias reviews proposal, design and specs; Chris confirms the split with 4C/4C.2 (Chris: article flags „Besitz qualifiziert“ and „Einschulung erforderlich“, merged before 2.1; 4C.2 delivers training assignment for later bonus bookings). Record decisions here.
  - 19.12.2026: Tobias approved proposal, design and specs; Chris' confirmation of the split with 4C/4C.2 and of D13 (status `KEINE_BERECHTIGTE_PERSON` in the `training` package) reported by Tobias as given.
- [x] 0.2 Pull `main` after Chris' article-flag change; resolve `Product`/article form overlap.
  - Chris' flags (PR #106, #107) were already merged into this branch (`e70649f`); `Product.qualifiesOwnership`/`requiresInstruction` exist, no conflict.

## 1. Catalogs and levels (backend)

- [x] 1.1 `CommissionModel` entity, company CRUD under `/api/company/commission-models` following `SpecialistArea`; tests for duplicate code, inactive model, tenant isolation, partner role.
- [x] 1.2 `Product.commissionModel` with DTO/request/form validation (inactive or foreign model rejected); tests.
- [x] 1.3 `CareerLevel` + `CareerLevelRate` entities and company resource (levels, rate matrix); validation of rank 1 = 0, increasing thresholds, rate range, delete rules; tests.
- [x] 1.4 `Partner.careerLevel` + `PartnerLevelChange`; new partners/imports at rank 1; manual change with reason; `commissionPercent` removed from DTOs/requests/import/export, entity writes 0; tests incl. import and partner export.
- [x] 1.5 Startup migration (D11, Migration Plan): „Stufe 1“ per company, partners assigned with cause `MIGRATION`, idempotent; test on second start.

## 2. Ledger (backend)

- [x] 2.1 `CommissionMovement` entity with indexes; `CommissionService` books one `SALE` per order line in `createOrder` (portal, company manual, shop); tests for PP basis, mixed models, missing model/rate, rounding per line, rejected/duplicate orders, shop path.
- [x] 2.2 One read helper for order commission (movements or legacy record) used by `OrderDto`, dashboards, mails and exports; tests for legacy and new orders.
- [x] 2.3 Company corrections endpoint with reason and same-company reference; company movement list with filters and sums; tests incl. foreign ids.
- [x] 2.4 Automatic promotion (D7) on fulfilment and correction with partner lock; tests for promotion, skip, no demotion, submitted order, new rates after promotion.
- [x] 2.5 Partner endpoints `/api/partner/career` and `/api/partner/commission-movements`; enabled articles with PP, QP and expected rate; shop catalogue unchanged; tests for scoping.
- [x] 2.6 Bonus pool endpoints (company only): inflow, use, correction, balance, history by kind; tests for balance check, partner role, tenant isolation.
- [x] 2.7 CSV exports (orders, commission) per data-export delta; tests.
- [x] 2.8 Demo seeder: models, two levels with demo rates, article models, movements for seeded orders (dev/demo only).

- [x] 2.9 `OrderItem` snapshots of commission model, Fachbereich and „Einschulung erforderlich“ (D12); tests for open/yes/no, later article change, legacy lines, shop path.
- [x] 2.10 Status `KEINE_BERECHTIGTE_PERSON` with close operation and handoff outcome (D13), agreed with Chris; tests for allowed states, stale revision, repeated close, closed case rejects confirmation, tenant isolation.

## 3. Frontend

- [x] 3.1 Company page „Karrierestufen“: levels list/form and rate matrix level × model; commission model catalog.
- [x] 3.2 Article form „Provisionsmodell“; partner form/list with career level and level change dialog with history.
- [x] 3.3 Company action „Ohne berechtigte Person abschließen“ with reason, once 4C.2 has a company view (otherwise backend only).
  - 19.12.2026: no company view of instruction cases exists yet; backend only (`CustomerInstructionService.closeWithoutEligiblePerson`).
- [x] 3.4 Company page „Provision“: movements with filters and sums, correction dialog, tab „Bonuspool“ with balance and history.
- [x] 3.5 Partner catalogue and cart with PP, QP and provisional commission preview (integer cents, half-up per line).
- [x] 3.6 Partner dashboard card „Punkte und Provision“ with notice; „Meine Provision“ movement list; order views label „vorläufig“.
- [x] 3.7 Browser check 1280 px and 390 px with `company-demo` and `partner-demo`.
  - 19.12.2026: headless Chromium (Playwright) on the local dev stack, all new and changed views at
    1280/390 px without script errors; cart preview 18,24 PP → 1,83 € matches the line rounding.
    The manual company order no longer shows a percent preview (rate depends on level and model).

## 4. Docs and release

- [x] 4.1 Update `CLAUDE.md` locked decision, `phase2_backlog.md` (B-03 superseded, decisions log), FSD commission section, deviations A-13/A-14, task plan 4T.1.
- [x] 4.2 Rehearsal main JAR ↔ new JAR on local PostgreSQL (migration, rollback start); record result here.
  Ergebnis 19.12.2026 (Prod-Profil `update`, eigene DB, `main` = `87d0bf3` mit Demo-Seed, eine Firma): Vorher
  3 Partner (5/10/15 %), 21 Bestellungen Σ 3931,20, 21 Provisionsdatensätze Σ 317,98. Nach Start der neuen Version:
  Tabellen und Spalten angelegt, je Firma „Stufe 1“ (0 QP), alle 3 Partner zugeordnet mit 3 Verlaufseinträgen
  `MIGRATION`, keine Bewegungen, keine Modelle und Sätze; Bestellsumme und Provisionsdatensätze unverändert. Zweiter
  Start: Prüfsumme des Verlaufs identisch, weiter eine Stufe. Rollback: alte Version startet ohne Fehler auf dem
  migrierten Schema, Summen unverändert. Partner ohne Stufe (wie von der alten Version angelegt) erhält beim nächsten
  Start der neuen Version „Stufe 1“ mit eigenem Verlaufseintrag.
- [x] 4.3 `./mvnw package -Dquarkus.http.test-port=8091`, `node --check` on changed JS, `git diff --check`, `openspec validate add-career-levels-and-commission-ledger --strict`; partnerportal-quality review.
  Ergebnis 19.12.2026: `./mvnw package` 512/512 grün, BUILD SUCCESS (nach Testkorrektur: Freischaltungen auf
  `partner-demo` werden nach den neuen Tests zurückgesetzt); `node --check` auf allen geänderten JS-Dateien ohne Fehler;
  `git diff --check` sauber; `openspec validate --strict` gültig. partnerportal-quality: Rollen und Mandant je Endpunkt,
  Partner nur über `CurrentPartner`, Geld als `BigDecimal` bzw. ganze Cent, deutsche Texte, Escaping und
  Doppelklickschutz geprüft, keine Befunde.

## 5. Review fixes (code review 19.12.2026)

- [x] 5.1 Company without levels (provisioned at runtime) gets „Stufe 1“ on demand instead of a 500 on partner create/import.
- [x] 5.2 Manual demotion holds: history stores the qualifying QP; after a manual change only higher thresholds promote.
- [x] 5.3 Startup migration rebuilds `customer_instruction_status_check`, so `KEINE_BERECHTIGTE_PERSON` is storable on an `update` schema.
- [x] 5.4 New and imported partners always start at rank 1 with history entry `START` (also in the demo seeder); no level choice on create.
- [x] 5.5 Company dashboard and order CSV mark movement-based commission as „vorläufig“.
  - Checks: `./mvnw package` 516/516 grün; Generalprobe `main` → neu → `main`: alte DB hatte die Prüfregel ohne
    neuen Status, neue Version ergänzt ihn, alte Version startet weiter; Playwright 1280/390 (Firmendashboard,
    Partneranlage, Verlauf „Anlage“); `openspec validate --strict` gültig.
