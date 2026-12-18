Teil A umgesetzt am 14.12.2026, Teil B beginnt mit B1. Entscheidungsbedarf für B2 siehe Abschnitt 4.

## 1. Backend

- [x] 1.1 B1: Test and persist independent nullable qualifiesOwnership and requiresInstruction fields per D4/D9. Cover company DTOs, create/update, foreign IDs, area removal, legacy rows, import and unrelated edits.
- [x] 1.2 `PartnerTraining` entity, record/delete with invariant (D2); sub-object lookup by id + partner + company; tests incl. Jan/Jun/Mar case, foreign event ids, tenant isolation, partner role.
  Ergebnis 14.12.2026: `PartnerTrainingResourceTest` (5 Tests). Aufnahme in einem deaktivierten Fachbereich wird
  wie bei der Artikelzuordnung abgelehnt (400); Löschen einer benötigten Grundschulung → 409.
- [x] 1.3 Training state derivation with injectable clock (D3); tests for `KEINE`, `GRUNDSCHULUNG`, `AKTUELL`, 365-day boundary.
  Statt Uhr-Bean: paketinterne Funktion `state(letzte GS, letzte WH, heute)`; Test über die API mit genau 365 Tagen
  (`AKTUELL`) und 366 Tagen (`GRUNDSCHULUNG`).
- [x] 1.4a Local B2 pilot. Company API lists, records and ends ownership with stored Fachbereich,
  date and proof reference validation, and company-row locking. Tested role and tenant boundaries,
  wrong partner, invalid input, retained history, and concurrent duplicate creation.
- [x] 1.4b Persist the requirement to review affected ownerships on an article or Fachbereich change,
  including when the catalog state changes back. Test concurrent catalog change and recording.
- [x] 1.5 Entitlement matrix endpoint (D6, D7); tests for all §11.3 combinations, inactive partner, inactive Fachbereich, future start.
- [x] 1.6 Demo seeder: sample trainings and ownership for local dev only using existing demo Fachbereiche.
  Teil A 14.12.2026: Der Seeder legt bereits die Fachbereiche WZ/EL an (keine neuen); drei Beispielschulungen für
  `PARTNER-DEMO` nur im Dev-Modus (Tests und VM-Demo bleiben ohne). Teil B: Beispiel-Warenbesitz in Dev ergänzt und per PostgreSQL geprüft. Keine echten Fachbereichsdaten vorweggenommen.

## 2. Frontend

- [x] 2.1 B1: Independent company article selectors with explicit open state. Test all combinations, reload and validation errors.
- [x] 2.2 Partner dialog "Schulungen" with matrix, forms and session isolation (D8).
  Teil A 14.12.2026: Zeilenaktion „Schulungen“ mit Matrix (Fachbereich, Schulungsstand, letzte Grundschulung/Wiederholung),
  Formular „Schulung eintragen“ und Liste mit „Löschen“; Dialogsitzung wie beim Nachweis. Teil B: Warenbesitz-Formular, Historie, Prüfsperre und Berechtigungsspalten lokal umgesetzt.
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
- [x] 4.4 B2 mit 1.4b–1.6 und 2.2 vervollständigen. Die lokale Besitz-API aus 1.4a steht bereits. Berechtigung bei fehlender Grundschulung, ungültigem Besitz und falschem Fachbereich testen. Krönchen allein berechtigt nie.
- [ ] 4.5 B2 separat wie 4.2 prüfen, Firmenfreigabe und finalen Paketlauf klären, Nachweise festhalten und erst dann archivieren. Die Häkchen aus Teil A gelten nur für Teil A.

### B1 verification, 17.12.2026

- The focused ArticleMasterResourceTest run failed in the two new cases before implementation. Full `./mvnw package -Dquarkus.http.test-port=8091` passed with 476 tests, zero failures, errors or skips.
- Playwright at 1280 and 390 px checked creation, independent selectors, German area validation, saved values on reopen, clearing to Offen, partner view and no horizontal page overflow.
- Local PostgreSQL with schema strategy `update`: packaged main db21be9 → B1 → main → B1. Both nullable columns were added on upgrade. Both probe articles retained their values during rollback and after starting B1 again.
- Independent review confirmed company scoping, transactional rollback and compatibility. Documented write tokens and verified POST explicitly in the browser. Strict OpenSpec validation, Node syntax and Git whitespace checks passed.

### Nachweis B2-Besitz-API, 18.12.2026

- `./mvnw package -Dquarkus.http.test-port=8091` vor der abschließenden Eingabevalidierung grün
  mit 480 Tests. Darin ist der bereits lokal vorhandene Nachweis-Paralleltest enthalten.
- Nach Review `./mvnw -Dtest=PartnerTrainingResourceTest -Dquarkus.http.test-port=8091 test`
  erneut grün mit 8 Tests, ohne Fehler oder Ausfälle. Der Test deckt auch Steuerzeichen und ein
  außerhalb des Pilotbereichs liegendes Beginndatum ab.
- Probe mit lokalem PostgreSQL, `main` f29a23f → B2 → `main` → B2. Die Tabelle
  `partner_ownership` wurde beim Upgrade angelegt. Der Probeeintrag blieb beim Rollback und beim
  erneuten Upgrade erhalten.
- Unabhängiges Review zu Mandantengrenzen und konkurrierenden Schreibzugriffen eingearbeitet.
  Besitz-API lokal. Dauerhafte Prüfsperre, Berechtigungsanzeige und Firmenformular bleiben offen.

### B2 Pilot, 18.12.2026

- Dauerhafte Prüfsperre bei Wechsel des Fachbereichs, Qualifikationsentzug und Deaktivierung
  des Fachbereichs. Wiederfreigabe im Pilot durch Beenden und neue Erfassung nach manueller Prüfung.
- Firmenmatrix mit Besitzhistorie, Berechtigung und Begründung. Browser bei 1280 und 390 px:
  Grundschulung, Besitz, Freigabe, Rückänderung, Prüfsperre und Beenden erfolgreich. Artikel-API-Fehler
  simuliert und vorhandene Schulungsdaten sichtbar. Lange Belegreferenz ohne Dialogüberlauf.
  Partneransicht enthält keine Firmenpflege.
- Paketlauf mit 483 Tests grün. Unabhängiges Review eingearbeitet. PostgreSQL main f29a23f → B2
  → main → B2: zwei Besitzdatensätze und beide Prüfmarker erhalten. Rollback-Fenster mit
  Katalogänderungen erfordern erneute Prüfung der betroffenen Besitzdaten.
- Dev-Demo-Ergänzung gestartet und per SQL verifiziert. Wiederholter Paketlauf nach der Demo-Ergänzung:
  B2-Testklasse 11/11 grün, andere Klassen nach langen Unterbrechungen mit HTTP 401 fehlgeschlagen,
  weiteren Lauf wegen Keycloak-Aufhängern abgebrochen. Release-Check offen.
- Change nicht archiviert. Firmenfreigabe des Piloten bleibt offen.

- GitHub PR #106: Test backend grün und gemergt. Firmenfreigabe offen.
