Teil A umgesetzt am 14.12.2026, Teil B beginnt mit B1. Entscheidungsbedarf für B2 siehe Abschnitt 4.

## 1. Backend

- [x] 1.1 B1: Test and persist independent nullable qualifiesOwnership and requiresInstruction fields per D4/D9. Cover company DTOs, create/update, foreign IDs, area removal, legacy rows, import and unrelated edits.
- [x] 1.2 `PartnerTraining` entity, record/delete with invariant (D2); sub-object lookup by id + partner + company; tests incl. Jan/Jun/Mar case, foreign event ids, tenant isolation, partner role.
  Ergebnis 14.12.2026: `PartnerTrainingResourceTest` (5 Tests). Aufnahme in einem deaktivierten Fachbereich wird
  wie bei der Artikelzuordnung abgelehnt (400); Löschen einer benötigten Grundschulung → 409.
- [x] 1.3 Training state derivation with injectable clock (D3); tests for `KEINE`, `GRUNDSCHULUNG`, `AKTUELL`, 365-day boundary.
  Statt Uhr-Bean: paketinterne Funktion `state(letzte GS, letzte WH, heute)`; Test über die API mit genau 365 Tagen
  (`AKTUELL`) und 366 Tagen (`GRUNDSCHULUNG`).
- [ ] 1.4 `PartnerOwnership` entity with stored Fachbereich, partial unique index, date rules, lock order partner → article with re-check (D5); tests incl. concurrent second active record, parallel flag removal, end twice, foreign ownership ids.
- [ ] 1.5 Entitlement matrix endpoint (D6, D7); tests for all §11.3 combinations, inactive partner, inactive Fachbereich, future start.
- [ ] 1.6 Demo seeder: Fachbereiche MF/R/SP/V and sample trainings for dev/demo only.
  Teil A 14.12.2026: Der Seeder legt bereits die Fachbereiche WZ/EL an (keine neuen); drei Beispielschulungen für
  `PARTNER-DEMO` nur im Dev-Modus (Tests und VM-Demo bleiben ohne). Offen für Teil B: Beispiel-Warenbesitz.

## 2. Frontend

- [x] 2.1 B1: Independent company article selectors with explicit open state. Test all combinations, reload and validation errors.
- [ ] 2.2 Partner dialog "Schulungen" with matrix, forms and session isolation (D8).
  Teil A 14.12.2026: Zeilenaktion „Schulungen“ mit Matrix (Fachbereich, Schulungsstand, letzte Grundschulung/Wiederholung),
  Formular „Schulung eintragen“ und Liste mit „Löschen“; Dialogsitzung wie beim Nachweis. Offen für Teil B:
  Warenbesitz-Formular, Besitz- und Berechtigungsspalten.
- [x] 2.3 Browser check 1280 px and 390 px with `company-demo`.
  Ergebnis 14.12.2026 (Teil A): Dialog öffnet; Wiederholung ohne Grundschulung → „Zuerst eine Grundschulung eintragen.“;
  Grundschulung + Wiederholung → „Aktuell (Krönchen)“; Löschen der benötigten Grundschulung → Meldung, Eintrag bleibt;
  Schließen und Öffnen für einen anderen Partner zeigt keine alten Daten; gewählter Fachbereich bleibt nach Löschen
  erhalten; bei 390 px kein horizontaler Überlauf (Matrix als Karten).

## 3. Release

- [x] 3.1 Rehearsal main JAR ↔ new JAR on local PostgreSQL; record result here.
  Ergebnis 14.12.2026 (Teil A, Prod-Profil `update`, `SEED_DEMO_DATA=true`, `main`-JAR = `7399906` aus frischem Klon):
  `main` legt Schema an → neues JAR legt `partner_training` an, Start ohne Fehler; eine Grundschulung per SQL →
  Neustart neues JAR ohne Fehler → `main`-JAR startet mit der zusätzlichen Tabelle ohne Fehler → neues JAR erneut ok,
  Eintrag erhalten. Kein ERROR in 5 Startprotokollen; Probe-Datenbank danach gelöscht. Teil B braucht eine eigene Probe.
- [x] 3.3 Codex adversarial review Teil A (14.12.2026) eingearbeitet: Aktualisieren nach Löschen setzt den gewählten
  Fachbereich des Entwurfs nicht mehr auf den ersten zurück (Auswahl bleibt, sonst „Bitte wählen“); nur die jüngste
  Ladeanfrage einer Dialogsitzung wird angezeigt (kein gelöschter Eintrag durch eine ältere Antwort).
- [x] 3.2 Deviation list (Einschulungsvorgang deferred to 4C.2, open questions Q1–Q10) and FSD/plan sync.
  Ergebnis 15.12.2026: A-12, FR-01 und Aufgabenplan 4C/4C.2 trennen Teil A (#97) von den offenen Firmenentscheidungen.

## 4. Umsetzung ab 17.12.2026 (Reihenfolge vor den offenen Altpunkten)

- [x] 4.1 B1 zuerst mit 1.1 und 2.1 auf eigenem Branch. Keine Änderungen an Bestellung, Provision oder Shop. Testfälle vor Code schreiben.
- [x] 4.2 B1 mit beiden Rollen, 1280/390 px und PostgreSQL-Upgrade/Rollback prüfen. Review, Maven-Paket auf 8091, JS-Syntax, Whitespace und OpenSpec prüfen. Change bis B2 offen lassen.
- [ ] 4.3 B2 vor 1.4/1.5 mit Firmenbeispielen abstimmen. Q1–Q3, Q5, Q7, Q10 in A-12 und D5/D6 nachführen. Chris hat die Pilotregeln und die Szenarien zum Nachweis und zur Sperre nach Artikeländerung festgelegt. Belegarten und Wiederfreigabe für Echtbetrieb offen.
- [ ] 4.4 B2 mit 1.4–1.6 und 2.2 umsetzen. Berechtigung bei fehlender Grundschulung, ungültigem Besitz und falschem Fachbereich testen. Krönchen allein berechtigt nie.
- [ ] 4.5 B2 separat wie 4.2 prüfen, Nachweise festhalten und erst dann archivieren. Die Häkchen aus Teil A gelten nur für Teil A.

### B1 verification, 17.12.2026

- The focused ArticleMasterResourceTest run failed in the two new cases before implementation. Full `./mvnw package -Dquarkus.http.test-port=8091` passed with 476 tests, zero failures, errors or skips.
- Playwright at 1280 and 390 px checked creation, independent selectors, German area validation, saved values on reopen, clearing to Offen, partner view and no horizontal page overflow.
- Local PostgreSQL with schema strategy `update`: packaged main db21be9 → B1 → main → B1. Both nullable columns were added on upgrade. Both probe articles retained their values during rollback and after starting B1 again.
- Independent review confirmed company scoping, transactional rollback and compatibility. Documented write tokens and verified POST explicitly in the browser. Strict OpenSpec validation, Node syntax and Git whitespace checks passed.
