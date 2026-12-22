## 1. Essential decisions and examples

- [ ] 1.1 Chris and Tobias agree service key, producer, snapshot fields, eligibility interface and deduplicated handoff. Write examples for self-instruction, replacement, two devices, set, discounted own purchase and return.
- [ ] 1.2 Record Q8, P2, P4 and proof/mail decisions in A-12. Review the status transition table, eligibility timing and access rules independently. Keep unsettled paths disabled.

## 2. Essential implementation for the pilot and after remaining decisions

- [x] 2.1 Implement and verify the internal persisted case, assignment history, entitlement checks and synthetic confirmation with idempotent handoff for standalone articles with quantity one. Test company-controlled replacement, tenant isolation and competing requests.
- [ ] 2.2 Connect 4C eligibility and the production order source agreed with Tobias and approved by the company. Verify missing historical facts and exclusion handling without inferring current catalog data. Local test acceptance is tracked in 5.5.
- [x] 2.3 Implement company assignment, partner acceptance and proof with server-side permissions. Test cross-partner denial, invalid files, stale confirmation and reassignment.
- [x] 2.4 Add durable customer notification and retries under existing mail redirection. Test delivery failure, retry and no customer response.
- [x] 2.5 Verify the handoff with Tobias using a test consumer. Resolve P3 before real integration. Actual bonus posting remains separate.

## 3. Essential verification

- [x] 3.1 Check company and partner flows at 1280 and 390 px. Test duplicate submission and access after reassignment.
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
- [ ] 5.2 Mit Tobias den produktiven Herkunftsvertrag und die Bestellwege vereinbaren, mit der Firma Q8, P2 und Sonderfälle klären. Die lokale Entscheidung von Chris ersetzt diese Abstimmung nicht.
- [x] 5.3 Nach Implementierungsfreigabe gespeicherte Testpositionen lesend prüfen. Mandanten- und Ausschlusstests aus design.md ergänzen.
- [x] 5.4 Getrennte Kennungen und Wiederholbarkeit mit Kollisions- und Paralleltest absichern. Bei Schemaänderung Upgrade und Rollback prüfen.
- [x] 5.5 Den von Chris am 22.12.2026 freigegebenen lokalen Bestellanschluss gemäß design.md und der Abnahmematrix umsetzen und prüfen, einschließlich 4C-Berechtigung, automatischem Ersatz und Berechtigungsverlust. A ist nach technischer Abnahme abgeschlossen; 5.2 und 2.2 bleiben bis zur gesonderten Freigabe offen.
  - [x] 5.5.1 Lokale Aktivierungsgrenze, bestätigte Einzelartikel, interne Herkunft und Relevanzprüfung umsetzen und prüfen.
  - [x] 5.5.2 Automatische Ersatzwahl unter Sperre umsetzen und prüfen: berechtigter Verkäufer zuerst, andernfalls geringste Zahl offener zugeteilter `order-test:`-Fälle je Firma und Partner, niedrigste ID bei Gleichstand. Firmenänderung und Berechtigungsverlust über bestehende interne Vorgänge prüfen.
  - [x] 5.5.3 Bestellanschluss aller drei Wege in derselben Transaktion sowie Wiederholung, parallele Verarbeitung, Mandantentrennung und Rollback entlang der Abnahmematrix verifizieren.
  - [x] 5.5.4 Unabhängige Diff-Prüfung, vollständige Testsuite und Paketbuild, strikte OpenSpec-Prüfung und Aktualisierung der Doku/Übergabe abschließen. Erst dann 5.5 abhaken.

### Review und Prüfung von Change A

- Der Verkäufer kann beim Lesen der Bestellung schon vor der Partnersperre geladen werden.
  Nach Erwerb der Sperre wird sein Zustand aktualisiert. Der Test mit zwei Transaktionen
  prüft, dass ein zwischenzeitlich deaktivierter Verkäufer keine Zuteilung erhält.
- Die fokussierten Tests für CustomerInstructionService bestanden einschließlich paralleler
  Fallanlage, gleicher Referenzen in beiden Quellen und mandantenfremder Positionsabfrage.
  Keine Schemaänderung und kein Browserzugang. 5.2 und 5.5 bleiben für die echte Anbindung offen.
- 21.12.2026: `./mvnw -Dtest=CustomerInstructionServiceTest -Dquarkus.http.test-port=8091 test` (16 Tests) und `./mvnw package -Dquarkus.http.test-port=8091` (601 Tests) erfolgreich. Jeweils 0 Fehler, 0 Fehlschläge und 0 übersprungen.

### Reihenfolge ab 21.12.2026

Chris stellt die Veröffentlichung zurück. Zuerst 5.2 und 5.5 abschließen. B beginnt erst,
wenn der echte Bestellablauf mit Testdaten geprüft wurde. Die Prüfung umfasst die automatische
Anlage genau eines Falls pro vereinbarter Leistung, keine Anlage bei zurückgerollter Bestellung,
Ausschlüssen oder unzulässigem Mandantenzugriff sowie Wiederholungen und konkurrierende Aufrufe.
Die produktive Aktivierung ist separat zu entscheiden. Empfehlung: erst mit nutzbarer Firmenverwaltung.

Diese Reihenfolge wird durch die lokale Freigabe am 22.12.2026 präzisiert. B hängt von 5.5 ab,
5.2 und 2.2 bleiben bis zur produktiven Abstimmung offen.

### Weiterführender Planreview 21.12.2026

- Unabhängiger Review (GPT-6.3 Astra, Low) empfiehlt Sperrreihenfolge Firma → Verkäufer vor
  Fremdschlüssel-Flush, insbesondere bereits vor Kundenanlage im Shop, sowie getrennte
  Testherkunft im bestehenden Eindeutigkeitsschlüssel. Die technischen Schritte und die
  Abnahmematrix stehen in design.md. Die Bestätigung der fachlichen Pilotoptionen durch Chris
  und die lokale Implementierung stehen noch aus; die Firmenantwort bleibt separat.
- Wiederholung des Ausgangstests vor dem Anschluss: `./mvnw -Dtest=CustomerInstructionServiceTest -Dquarkus.http.test-port=8091 test`, 16 Tests, 0 Fehler, 0 Fehlschläge, 0 übersprungen. `openspec validate add-customer-instruction-process --strict` und `git diff --check` erfolgreich.

### Lokale Freigabe 22.12.2026

Chris hat Bestellerstellung, alle drei Bestellwege, ausdrücklich bestätigte Test-Einzelartikel
mit Menge eins, die Behandlung der Eigenrabatte, automatische Ersatzzuteilung mit anschließender
Änderungsmöglichkeit durch die Firma und minimale lokale Änderungen am Bestellcode freigegeben.
Bei mehreren berechtigten Ersatzpartnern gilt die geringste Zahl offener zugeteilter Fälle aus
dem lokalen Bestellanschluss pro Firma/Partner, bei Gleichstand die niedrigste Partner-ID.
Der produktive Herkunftsvertrag und die Firmenentscheidung bleiben offen. Für den Beginn von B
genügt der lokale Abschluss von 5.5 mit dokumentierten, bestandenen Prüfungen. Die übergeordnete
2.2 und Firmenaufgabe 5.2 benötigen die ausstehenden Abstimmungen.

### Implementierung und gezielte Prüfung 22.12.2026

- Code in `CustomerInstructionService`, `OrderService` und `ShopOrderService` umgesetzt,
  ohne neue Tabellen, Spalten oder öffentliche Schnittstellen. Aktivierung in DEV/TEST über die
  serverseitige Liste `papo.instruction.pilot.articles` mit Paaren `Firma-ID:Artikel-ID`.
  Standardmäßig leer; `LaunchMode.NORMAL` ist ausdrücklich gesperrt.
- Plan-/Diff-Review und Sicherheitsreview (GPT-6.3 Astra) fanden eine mögliche veraltete
  Aktivitätsprüfung nach Sperrerwerb; der erste REST-Test zeigte den abgelösten Verkäufer aus
  dem Partnerlogin. Beide Fälle korrigiert: kanonischen Verkäufer sperren und aktualisieren,
  Neuanlage bei Inaktivität abbrechen, für Shop wie nicht erreichbare Shops 404 liefern.
  Wiederholungen bestehender Fälle dürfen die Zuteilung bei späterer Deaktivierung behalten.
  Im abschließenden statischen Review keine Blocker.
- `./mvnw -Dtest=CustomerInstructionServiceTest,OrderInstructionPilotIntegrationTest,CustomerInstructionOrderEntryPointTest -Dquarkus.http.test-port=8091 test`: **28 Tests**, 0 Fehler, 0 Fehlschläge, 0 übersprungen (PostgreSQL 18, Keycloak lokal in Dev Services). Alle Bestellwege einschließlich Gast/Shopkonto, Lastwahl, Quellkollision, manuelle Ersatzzuteilung, Berechtigungsverlust und vollständiger Rücklauf bei Rollback geprüft. Zweimaliger paralleler Shop-Checkout und parallele verschiedene Aufträge bestanden. Die neue Aktivitätsprüfung wurde mit einem bereits geladenen Partner und einer zweiten Transaktion zur Deaktivierung geprüft.
- Der normal gepackte Modus ist durch die Codeprüfung der Laufzeitgrenze abgedeckt; die
  Integrationstests laufen im Testmodus. Kein separater Start des gepackten Backends erfolgt.
- Der erste Gesamt-`test`-Lauf nutzte versehentlich das lokale JDK 25; die JVM brach nach
  135 bestandenen Tests im `CustomerExportResourceTest` mit Exit 134 ab. Wiederholung mit
  dem Projekt-JDK 21.0.9 brach in der Sandbox an derselben Stelle mit Exit 134 ab.
  Der außerhalb der Sandbox freigegebene Wiederholungslauf mit JDK 21.0.9 bestand auch den
  Kundenexport und alle übrigen Prüfungen.
- `JAVA_HOME=$(/usr/libexec/java_home -v 21) ./mvnw -Dquarkus.http.test-port=8091 test`
  (außerhalb der Sandbox): **613 Tests**, 0 Fehler, 0 Fehlschläge, 0 übersprungen.
  `JAVA_HOME=$(/usr/libexec/java_home -v 21) ./mvnw -DskipTests -Dquarkus.http.test-port=8091 package`:
  BUILD SUCCESS, die bereits vollständig bestandene Testsuite wurde zum Packen nicht wiederholt.
  `openspec validate add-customer-instruction-process --strict` und `git diff --check` erfolgreich.
- Lokale technische Abnahme von A abgeschlossen. Keine Schemaänderung; kein neuer
  PostgreSQL-Schema-Rollback nötig. Firma und Tobias klären weiterhin 5.2 und 2.2 vor
  produktiver Anlage. B kann auf dem geprüften lokalen Stand geplant werden.

## Planungsübergabe für B, C und D am 22.12.2026

Stand: **12/21 Aufgaben abgeschlossen**. Für B liegt im `design.md` ein Planungsentwurf mit
Entscheidungspunkten, Wiederverwendung des bestehenden internen Services und Abnahmematrix vor.
Der [A–D-Aufgabenplan](../../../Specification/AUFGABENPLAN_2026-12.md#4c2--reihenfolge-a-bis-d)
enthält die Ausführungsreihenfolge B0–B3, C, D und die gespeicherte Modell-/Datei-Zuständigkeit.

- Als Nächstes B0 (Teilumfang von 2.3/3.1) mit Chris bestätigen. Agent GPT-6.2 Sol High präzisiert
  Proposal, Design, relevante Capability-Szenarien und B-Unteraufgaben; ein unabhängiger
  Planreview prüft die Vertrauensgrenzen. Erst dann REST-/DTO-Vertrag, Backend, Firmenoberfläche
  und Abnahmetests freigeben. Die existierenden Schreiboperationen sind als geprüfte Bausteine
  verfügbar. Keine B-Aufgabe wurde heute implementiert oder als abgeschlossen markiert.
- C vervollständigt den Partner-/Nachweisteil von 2.3/3.1 nach B. D gehört zu 2.4 nach C.
  2.5 benötigt den gemeinsamen Testverbraucher mit Tobias, 1.1/1.2/2.2/5.2 die ausstehenden
  betrieblichen/technischen Entscheidungen; 3.2 den Abschlussreview, ggf. Schema-Rollback,
  Gesamttest und Archivierung erst bei abgeschlossenem Scope.
- Der zusätzliche angeforderte Übergabereview war wegen des Modelllimits nicht ausführbar.
  Der Orchestrator hat Ist-Code, Aufgaben und Prüfbelege abgeglichen; der unabhängige B-Planreview
  vor der Implementierung bleibt offen.
- Dokumentationsprüfung: 20 neue/aktualisierte relative Markdown-Links und Überschriftenziele
  geprüft, `openspec validate add-customer-instruction-process --strict` sowie `git diff --check`
  erfolgreich. Aufgaben bleiben 12/21; in dieser Übergabearbeit keine Backend- oder Frontendänderung
  und keine erneute Laufzeitprüfung.

## 6. Change B – Firmenverwaltung (Teil von 2.3 und 3.1), 22.12.2026

Vertrag: design.md, Abschnitt „B0“. Umsetzung mit Claude Opus 5.6 auf Wunsch von Chris statt der
GPT-Matrix; unabhängige Reviews in getrenntem Kontext.

- [x] 6.1 B0: Entscheidungen von Chris, REST-Vertrag und Szenarien festhalten.
- [x] 6.2 Unabhängiger Planreview, Befunde einarbeiten.
  - 22.12.2026, Opus 5.6 in getrenntem Kontext, nur lesend: keine Blocker. Eingearbeitet: Pflichtfeld `revision`,
    Neuladen auch nach 400, NUL-Prüfung beim Grund, Prüfreihenfolge, Laufzeittest für den Auslöser, fehlende Position und Wiederholungen.
- [x] 6.3 B1: Firmen-API, Grund im Verlauf, gemeinsame Kandidatenabfrage. REST-Tests für Rechte, Mandanten, Herkunft, Revision, Konkurrenz, Abschluss und Korrektur.
- [x] 6.4 B2: Seite „Einschulungen“ mit Liste, Filtern, Detail und Aktionen, nur lokal sichtbar.
- [x] 6.5 B3: Vollständiger Backend-Build, unabhängiger Diff- und Sicherheitsreview, Browser 1280/390 px, PostgreSQL-Upgrade/Rollback, gepacktes Backend liefert 404, Doku und Handoff.

### Prüfung von Change B, 22.12.2026

- **Tests:** 620 Tests, 0 Fehler, 0 Fehlschläge, 0 übersprungen (JDK 21, `./mvnw test`, in zwei parallelen
  Hälften mit 341 und 279 Tests auf Port 8091 und 8092). Neu ist `CompanyInstructionResourceTest` mit 7 Tests,
  nach den Reviewkorrekturen erneut bestanden. `./mvnw -DskipTests package` erfolgreich.
- **Diff- und Sicherheitsreview** (Opus 5.6, getrennter Kontext, nur lesend): keine Blocker, keine
  Sicherheitsbefunde. Behoben: verspätete Detailantwort konnte einen geschlossenen Dialog wieder öffnen oder
  einen neueren Stand ersetzen; Zuteilung löschte gesetzte Filter. Tests für Kundennamen in der Liste und
  Bestellung einer fremden Firma ergänzt.
- **Browser** (Chromium, 1280 und 390 px, echte lokale Testbestellungen): Liste, Filter, Zuteilung, Konflikt mit
  Neuladen, Doppelklick mit genau einer Anfrage, Abschluss, Korrektur, Escaping, Firma Zwei leer, Partner ohne
  Menüpunkt. Kein seitliches Scrollen der Seite; die Tabelle ist bei 1280 px 9 px breiter als ihr Rahmen und
  scrollt darin.
- **PostgreSQL 16**, gepackte Stände A (`b2ffaa4`) → B → A → B auf eigener Probedatenbank: Fall, Verlauf und Grund
  bleiben erhalten, A schreibt nach dem Rollback weiter. Kein SQL nötig.
- **Normalbetrieb:** Das gepackte Backend liefert für alle fünf Routen 404, auch mit gesetzter Artikelliste.
- Zum Zeitpunkt von B blieben 2.3 und 3.1 offen, der Partnerteil folgte mit C. Die visuelle Abnahme
  durch Tobias steht aus.

## 7. Change C – Durchführung und Nachweis (Teil von 2.3 und 3.1), 22.12.2026

- [x] 7.1 C0: Pilotentscheidungen, Zugriff, REST-Vertrag und Szenarien festhalten.
- [x] 7.2 Unabhängiger Planreview, Befunde einarbeiten.
  - 22.12.2026, Opus 5.6 in getrenntem Kontext, nur lesend: kein struktureller Blocker, neun Präzisierungen in C0 übernommen
    (u. a. Revision bei Annahme, Laden erst nach der Sperre, eindeutiger Nachweis, Hashaufbau, Eingabegrenzen, Telefonnummer).
- [x] 7.3 Partner-API mit Annahme, Termin, Bestätigung und Nachweis; Firmendetail erweitern; REST-Tests.
- [x] 7.4 Seite „Meine Einschulungen“ und Nachweis in der Firmenansicht, nur lokal sichtbar.
- [x] 7.5 Vollständige Tests, Paketbuild, Diff- und Sicherheitsreview, Browser 1280/390 px, PostgreSQL-Upgrade/Rollback, gepacktes Backend 404, Doku und Handoff.

### Prüfung von Change C, 22.12.2026

- **Tests:** 627 Tests auf dem Endstand, 0 Fehler, 0 Fehlschläge, 0 übersprungen (JDK 21, `./mvnw test`, zwei parallele
  Hälften mit 307 und 320 Tests). Neu ist `PartnerInstructionResourceTest` mit 7 Tests: Annahme, Bestätigung,
  Wiederholung, Datei, Neuzuteilung, Rechte und konkurrierende Zugriffe. `./mvnw -DskipTests package` erfolgreich.
- **Diff- und Sicherheitsreview** (Opus 5.6, getrennter Kontext, nur lesend): keine Blocker, keine Sicherheitslücke.
  Behoben: Terminspeichern oder ein Konflikt löschte eine begonnene Bestätigung; Zeilenumbrüche konnten die Bemerkung
  über die Grenze bringen; extreme Termine werden mit 400 abgelehnt. Tests für Hash, Dateigröße, Download-Header und
  Datenschutz ergänzt. Das Review lief vor diesen Korrekturen.
- **Browser** (Chromium, echte lokale Testbestellungen): Partnerablauf bei 1280 und 390 px mit Annahme, Termin, falscher
  Datei, Papier- und Onlineformular, Doppelklick mit genau einer Anfrage und Neuzuteilung bei offenem Dialog;
  Firmenansicht mit Nachweis und Download bei 1280 px. Keine Skriptfehler.
- **PostgreSQL 16**, gepackte Stände B (`51d1407`) → C → B → C auf eigener Probedatenbank: Fall, Annahme, Termin und
  Nachweis bleiben erhalten, B schreibt nach dem Rollback weiter. Kein SQL nötig.
- **Normalbetrieb:** Das gepackte Backend liefert für alle Firmen- und Partnerrouten 404.
- 2.3 und 3.1 sind damit für den lokalen Piloten erfüllt. P4 und die visuelle Abnahme durch Tobias bleiben offen.

## 8. Change D – Mails nach der Bestätigung (2.4), 22.12.2026

- [x] 8.1 D0: Entscheidungen, Mailtexte, Vertrag und Szenarien festhalten.
- [x] 8.2 Unabhängiger Planreview, Befunde einarbeiten.
  - 22.12.2026, Opus 5.6 in getrenntem Kontext, nur lesend: drei Blocker (Wettlauf zwischen Versand und Korrektur,
    Fehler beim Aufbereiten, Wiederbeleben gestoppter Mails) und drei weitere Befunde im Vertrag behoben. Drei
    fachliche Fragen hat Chris entschieden.
- [x] 8.3 Outbox, Mailinhalte, Korrekturmail, erneutes Senden, Kontaktfelder im Firmenprofil; Telefonnummer auch nach der Bestätigung; Tests.
- [x] 8.4 Versandstatus, Auswahl „Grund mitteilen“, Hinweis im Partnerformular, Kontaktfelder in der Oberfläche.
- [x] 8.5 Vollständige Tests, Paketbuild, Diff- und Sicherheitsreview, Browser mit Mailpit, PostgreSQL-Upgrade/Rollback, Doku und Handoff.

### Prüfung von Change D, 22.12.2026

- **Tests:** 638 Tests auf dem Endstand, 0 Fehler, 0 Fehlschläge, 0 übersprungen (JDK 21, `./mvnw test`, zwei parallele
  Hälften mit 313 und 325 Tests). Neu ist `InstructionEmailTest` mit 11 Tests: Inhalt und Anhang, Korrektur vor, während
  und nach dem Versand, unklare Zustellung, Absturz, Wiederholung, Rechte und Kontaktfelder. `./mvnw -DskipTests package`
  erfolgreich.
- **Diff- und Sicherheitsreview** (Opus 5.6, getrennter Kontext, nur lesend): keine Lücke bei Mandanten, Rollen oder
  Einschleusung. Ein Blocker behoben: Die Größenmeldung des Mailclients wurde nicht als „Anhang zu groß“ erkannt. Außerdem
  behoben: weitere eindeutige Serverfehler, Wiederholung nach einer Korrektur, Verlust einer begonnenen Korrektur beim
  erneuten Senden, fehlender Logeintrag bei Aufbereitungsfehlern. Das Review lief vor diesen Korrekturen.
- **Browser** (Chromium, 1280 px, Firmenansicht auch 390 px) mit echten lokalen Testbestellungen und Mailpit: Mail mit
  Anhang, Firmenmail, gestoppte Mails, Korrekturmail mit Grund, erneutes Senden nach ergänzter Adresse, Kontaktfelder.
- **PostgreSQL 16**, gepackte Stände C (`7230a2e`) → D → C → D auf eigener Probedatenbank: Fall, Mailzeile und
  Kontaktfeld bleiben erhalten, C schreibt nach dem Rollback weiter. Kein SQL nötig.
- **Normalbetrieb:** Das gepackte Backend liefert für alle Routen 404 und erzeugt daher keine Einschulungsmails.
- Nicht geprüft: Annahme großer Anhänge durch den echten Mailserver. Mailtexte sind von Chris freigegeben, nicht von der Firma.

## 9. Gesamtreview A bis D, 22.12.2026

- [x] 9.1 Codex Adversarial Review (GPT-6.3 Astra, statisch, `origin/main...57b1b72`): „needs-attention“, zwei Befunde mit Stufe hoch.
- [x] 9.2 Beide Befunde beheben und mit Regressionstests absichern.
  - Einschulungsmails wurden auch im Normalbetrieb verarbeitet. Bestellauslöser, REST und Versand nutzen jetzt
    dieselbe Prüfung und laufen nur in DEV/TEST. Dabei auch den Startmodus `RUN` geschlossen, den die alten Sperren
    durchließen. Die Aussage zu Change D, im Normalbetrieb gebe es keine Einschulungsmails, galt nur für neue Fälle.
  - Während einer Neuzuteilung konnte der bisherige Partner noch Kundendaten lesen. Detail und Nachweis lesen den Fall
    jetzt in einer Abfrage unter geteilter Sperre.
  - Beide Tests scheiterten am alten Stand und bestehen am neuen.
  - Gepacktes Backend mit aktivem Mailversand (Umleitung an Mailpit) und einer wartenden Mail: alter Stand sendet sie nach 32 s, neuer Stand
    lässt sie nach 75 s unverändert.
  - Volle Suite auf dem Endstand: 640 Tests (313 + 327), 0 Fehler, 0 Fehlschläge, 0 übersprungen; Paketbuild erfolgreich. Keine Schemaänderung.

## 10. Übergabe an die Provision (Teil von 2.5), 22.12.2026

- [x] 10.1 Zustimmung von Tobias zum Vorschlag in design.md einholen und Antworten festhalten.
- [x] 10.2 Interne Abfrage aller fertigen Ergebnisse einer Firma ergänzen, `performedOn` mitliefern und prüfen.
- [x] 10.3 Testverbraucher mit den Fällen aus design.md, nur im Testcode.
  - 22.12.2026: `InstructionResultHandoffTest` mit 7 Tests. Volle Suite 647 Tests ohne Fehler, danach nur noch dieser Test
    verschärft und erneut bestanden. Review (Opus 5.6, getrennter Kontext): kein Fehler im Produktivcode, drei Schwächen im
    Test behoben. Gegenprobe: Ohne Firmenfilter schlägt der Test fehl. Keine Schemaänderung.
  - 2.5: Tobias hat den Test am 22.12.2026 abgenommen. `PilotResult` reicht ihm für die Bonusbuchung, das Muster mit dem
    eindeutigen Schlüssel übernimmt er. Gemergt mit #121. P3 ist vor der echten Buchung weiter zu klären.
