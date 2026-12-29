# PAPO – Next-Session-Context

**Stand:** 26.12.2026. Operative Übergabe; volatile Angaben beim Start prüfen.
Stabile Regeln stehen in `AGENTS.md` und `CLAUDE.md`. Der beschlossene/noch zu
beschließende Ausbau ist in [PRODUCT_COMPLETION_PLAN.md](PRODUCT_COMPLETION_PLAN.md)
geordnet. Dieses Dokument bleibt der einzige operative Session-Handoff.

## Stand 26.12.2026 — hier einsteigen

**Lage:** Vom Diplomarbeitsumfang her ist die App fertig, siehe [PFLICHTENHEFT_ABGLEICH.md](PFLICHTENHEFT_ABGLEICH.md)
(**zuerst lesen**: was erfüllt ist, was gegenüber der Firma fehlt, was noch zählt). Das
[Protokoll vom 22.12.2026](../Documentation/Besprechungsprotokolle/Besprechungsprotokoll_22_12_2026.txt) bestätigt das und ist
das neueste. Keine großen neuen Funktionen beginnen, zuerst Doku und Präsentation.

**Git, geprüft am 26.12.2026 abends:** `main` stand vor diesem Stand auf `56018dd`. Offen ist **PR #122** (`feat/personal-partner-logins`,
Code abgenommen). **Chris wartet auf Tobias' Blick auf die Gestaltung, nicht mergen**, danach Deploy prüfen und
`add-personal-partner-logins` archivieren. Folien, Doku und Demo-Unternehmen vom 26.12.2026
kommen über den eigenen Branch `docs/stand-2026-12-26` nach `main`, ohne den Code von #122. `prompt-register.md`, `.agents/skills/*`, Screenshots und Stashes bleiben unberührt.

**Am 26.12.2026 erledigt:** Gutscheine und Aktionen in Fragebogen (43 bis 45) und Abweichungsliste (A-16). Folien nach dem
Protokoll vom 22.12. umgestellt. Technische Doku und Anforderungsmatrix aktualisiert. Demo-Unternehmen „Alpenwerk Handels
GmbH“ in den lokalen Demo-Daten, VM unverändert. Feature-Liste, Fortschrittsbericht, Fragebogen und Abweichungsliste als
PDF in Chris' Downloads. Backend: 658 Tests grün.

**Nächste Schritte in dieser Reihenfolge:**

1. **Chris:** PDFs durchsehen, Abweichungsliste und Fragebogen an Prof. Hammer, Feature-Liste und Bericht an Tobias.
2. **Chris:** Folien und Doku durchsehen, Präsentation mit Stoppuhr proben, Demo lokal mit beiden Logins durchklicken.
3. #122 nach Freigabe mergen, vorher `main` in den Branch holen (Konflikt in `docs/SETUP.md` möglich).
4. Mit Tobias klären: Profilbild in „Basic“ erlauben (Punkt 14 der Firma). Tobias prüft UI-Texte und Screenshots, danach
   gemeinsamer Abgleich der Doku.
5. Später und nur auf Wunsch: Änderungsprotokoll, Rollen Admin/Mitarbeiter und Einladung per E-Mail als eigene Changes.

**Arbeitsweise mit Chris:** Fachliche Fragen, Abweichungen und Unklarheiten sofort im Auswahlfenster stellen, nichts annehmen.
In Claude-Sitzungen hauptsächlich Opus 5.6. Kurze Antworten, ein Befehl je Codeblock. Zeiten nach jedem Block in WorkAddict.

**Sitzungswechsel:** Seit 21.12. startet `~/.local/share/ai-handoff/` in **neuen** Terminals automatisch, wenn `claude` oder
`codex` ohne Optionen aufgerufen wird: Hinweis zum Aktualisieren der Übergabe ab 70 % Kontext oder 90 % Nutzungslimit,
Neustart ab 75 %, Anbieterwechsel ab 95 %. Vor dem 26.12.2026 abends gestartete Sitzungen
laufen noch mit `umask 077`: dort Backend-Tests mit `umask 022` starten, sonst scheitert der Keycloak-Testcontainer
(„Permission denied“ bei `upconfig.json`). Neue Sitzungen sind repariert. Am 26.12. waren mehrere
Claude-Sitzungen gleichzeitig offen: vor dem Schreiben prüfen, dass keine andere im selben Projekt arbeitet.

## Stand 22.12.2026 (4C.2 A bis D gemergt) — vorheriger Stand

**Change A bis D von 4C.2 sind lokal abgenommen**, je ein Commit
(A: `b2ffaa4`, B: `51d1407`, C: `7230a2e`, D: `57b1b72`), danach die Korrekturen aus dem Codex-Gesamtreview. **PR #119 ist seit 22.12.2026 auf `main` (`e251250`) und deployt.** Deploy grün; öffentliche Seiten 200, Firmenprofil- und
Einschulungsrouten ohne Login 401. Mit Login wurde auf der VM nicht geprüft. `prompt-register.md`, `.agents/skills/*`, Screenshots und die beiden
Stashes sind unverändert lokal.

- **B:** Seite „Einschulungen“ der Firma mit Liste, Filtern, Detail, Zuteilen/Ersetzen (Grund optional),
  Abschluss ohne berechtigte Person und einmaliger Korrektur. Nur Fälle aus lokalen Testbestellungen, nur
  DEV/TEST; gepackt antwortet die API mit 404 und der Menüpunkt fehlt.
- **C:** Partnerseite „Meine Einschulungen“: annehmen, Termin, Durchführung per Onlineformular oder Papierformular
  bestätigen. Die Firma sieht und lädt den Nachweis. Pilotannahmen von Chris: gemeinsames Partnerkonto plus eingegebener
  Name, Neuzuteilung bis zur Bestätigung, PDF/JPEG/PNG bis 10 MiB.
- **D:** Mails an Endkunde (mit Bemerkung und Papierformular) und Firma nach der Bestätigung, Korrekturmail an den
  Endkunden, Versandstatus und erneutes Senden im Fall, Kontaktfelder im Firmenprofil. Die gemeinsame Outbox zählt
  Fehler beim Aufbereiten jetzt für alle Mailarten als Versuch.
- **Vertrag und Prüfbelege:** `design.md` Abschnitte B0, C0 und D0, `tasks.md` Abschnitte 6 bis 8 im Change
  `add-customer-instruction-process`.
- **Lokal ausprobieren:** Backend mit `PAPO_INSTRUCTION_PILOT_ARTICLES=1:<Artikel-ID>` starten. Der Artikel
  braucht Fachbereich und „Einschulung erforderlich“. DEV legt die Datenbank bei jedem Start neu an.
- **Modelle:** In Claude-Sitzungen hauptsächlich Opus 5.6 (Chris, 22.12.2026).

**Drei Stränge parallel, Stand 22.12.2026 (Reihenfolge jetzt oben):**

1. **2.5 Übergabe an die Provision:** Vorschlag im Design von `add-customer-instruction-process`, Aufgaben 10.1 bis 10.3.
   Tobias hat am 22.12.2026 zugestimmt und wünscht zusätzlich das Durchführungsdatum. 10.2 und 10.3 sind auf
   `feat/instruction-result-handoff` umgesetzt (lokal, 647 Tests grün). Offen: Push, PR und Blick von Tobias.
2. **Persönliche Partner-Logins:** neuer Change `add-personal-partner-logins`, Entscheidungen von Chris liegen vor, Tobias ist einverstanden. Umsetzungsbereit. Danach folgen
   als eigene Changes Änderungsprotokoll, Rollen Admin/Mitarbeiter und Einladung per E-Mail.
3. **Firmentermin:** [Fragebogen](../Documentation/Fuer_Kunden/Quellen/Firmentermin_Fragebogen.md) mit 8 Pflichtfragen und
   [Zusatzblatt Teamprovision](../Documentation/Fuer_Kunden/Quellen/Firmentermin_Zusatzblatt_Teamprovision.md). Termin offen.

Offen bleiben in 4C.2 außerdem 1.1, 1.2, 2.2, 5.2 und der Abschluss 3.2. Q8, P2, P4, P1 und P3 liegen für den Echtbetrieb bei
Firma und Tobias. Die Gegenbestätigung durch den Endkunden ist ein späterer eigener Schritt. Fachliche Fragen stellt Claude
Chris sofort im Auswahlfenster (Wunsch vom 22.12.2026).

**Bekannt:** `tools/dev_frontend_server.py` verliert unter Last Verbindungen (Warteschlange 5), Seiten bleiben dann
leer. Neu laden hilft.

## Stand 22.12.2026 (vor B) — vorheriger Stand

**Change A lokal abgeschlossen.** Auf `feat/instruction-order-source` (HEAD `7cfd1723`)
liegt die gesamte bisherige Umsetzung uncommittet. Bestehende Änderungen, Stashes, das private
Register und lokale Dateien erhalten. Chris hat Commit, Push und Merge zurückgestellt.
Zuerst Git- und OpenSpec-Stand verifizieren. Commit-Vorschlag: `Bestellanbindung für Einschulung lokal absichern`.

- Chris hat Bestellerstellung für Partnerportal, Firmenbestellung und Shop bestätigt, ausschließlich
  ausdrücklich bestätigte Test-Einzelartikel mit Menge eins. Bei eigenen Bestellungen bleiben
  Nullrabatt und fehlender Rabatt ungeklärt; positiver Eigenrabatt schließt den Fall aus.
- Berechtigter Verkäufer zuerst; sonst automatisch berechtigter Ersatz derselben Firma und
  desselben Fachbereichs mit den wenigsten offenen Zuteilungen des neuen Bestelltests.
  Gleichstand: niedrigste Partner-ID. Firma kann die Zuteilung ändern. Ohne geeigneten
  Ersatz bleibt der Fall offen. Q8 und P2 bleiben vor Echtbetrieb bei der Firma offen.
- Der neue Aufruf läuft in derselben Bestelltransaktion. Firma und Verkäufer werden vor den
  Schreibzugriffen gesperrt. Der Testanschluss ist standardmäßig deaktiviert und ausschließlich
  im DEV-/TEST-Modus nutzbar. Konfiguration `papo.instruction.pilot.articles` als Kommaliste
  `Firma-ID:Artikel-ID` mit den ausdrücklich bestätigten Testartikeln. Neuer Leistungsschlüssel
  `order-test:<Auftrag>:<Position>`, getrennt von den beiden bisherigen Testquellen.
- **Prüfung:** `./mvnw -Dtest=CustomerInstructionServiceTest,OrderInstructionPilotIntegrationTest,CustomerInstructionOrderEntryPointTest -Dquarkus.http.test-port=8091 test` (28/28),
  `JAVA_HOME=$(/usr/libexec/java_home -v 21) ./mvnw -Dquarkus.http.test-port=8091 test`
  (613/613 außerhalb der Sandbox) und `JAVA_HOME=$(/usr/libexec/java_home -v 21) ./mvnw -DskipTests -Dquarkus.http.test-port=8091 package` erfolgreich.
  Der Exporttest hatte innerhalb der Sandbox mit JDK 25 und JDK 21 jeweils die JVM abgebrochen;
  außerhalb vollständig grün. Unabhängiger Review und Sicherheitsreview abgeschlossen.
  Keine Schemaänderung. Details in [tasks.md](../openspec/changes/add-customer-instruction-process/tasks.md).
- **Nächstes Paket B:** Firmenverwaltung für die lokalen Fälle planen und prüfen. 5.5 ist
  vollständig erledigt. 5.2 und die übergeordnete 2.2 bleiben bis zur gesonderten produktiven
  Abstimmung mit Firma und Tobias offen. Erst nach B, C und D den gesamten Change abschließen.
  Für B die neue automatische und manuelle Zuteilungsregel und die bestehende Ergebnis-/Korrekturlogik berücksichtigen.
  Keine echte Fallautomatik oder Bonusbuchung ohne die jeweilige Firmenfreigabe.

### Konkreter Einstieg in die nächste Sitzung

1. `AGENTS.md` und diesen Handoff lesen; `git status -sb`, `git stash list`, `git diff`,
   `git rev-parse --short HEAD`, `openspec list --json` prüfen. Der geprüfte Snapshot ist
   `feat/instruction-order-source` auf `7cfd172`, Basis `origin/main` `02ffb96`, zwei vorhandene
   Stashes. A-Code und die zwei neuen Testklassen sind noch lokal/uncommittet. Keine Dateien oder
   Stashes verwerfen, keinen Commit/Push/Merge oder Branchwechsel ohne Chris' Auftrag durchführen.
2. [A–D-Aufgabenplan](AUFGABENPLAN_2026-12.md#4c2--reihenfolge-a-bis-d) lesen. Dort stehen B0–B3,
   C, D und der gemeinsame Test mit Tobias sowie eine konkrete Modell- und Datei-Zuständigkeit.
   Als technische Grundlage [B-Planungsentwurf](../openspec/changes/add-customer-instruction-process/design.md#b--firmenverwaltung-planungsübergabe-22122026),
   [OpenSpec-Tasks](../openspec/changes/add-customer-instruction-process/tasks.md),
   [Prüffälle](../Documentation/Prueffaelle_Einschulung.md) und A-12 abgleichen.
3. **Zuerst B0:** Firma-Ansicht und Herkunfts-/Sichtbarkeitsgrenze, Listen-/Detailfelder, Filter,
   berechtigte Kandidaten, erlaubte Aktionen, Revision, Status und Testdaten festlegen. Bei offenen
   fachlichen Entscheidungen Chris über Auswahlfragen mit Empfehlung fragen und auf **alle**
   Antworten warten; das Auswahlfenster bleibt nur während der laufenden Sitzung offen.
   Bereits bestätigte A-Regeln und die Ersatzwahl nicht erneut abfragen. Die Empfehlung lautet,
   B zunächst auf `order-test:`-Fälle aus A zu begrenzen. Entscheidung und Planreview festhalten.
4. Nach B0 neuen REST-/DTO-Vertrag und Testaufgaben freigeben. Die interne Zuteilung, erneute
   Berechtigungsprüfung, erfolglose Suche mit Abschlussgrund, Revision, Ergebnis und Korrektur
   sind bereits implementiert und als Bausteine für B verfügbar. Die Firmen-Resource, Listen-/
   Detailabfragen, Kandidatenanzeige und Firmenoberfläche sind noch zu planen/umzusetzen. Vor B-Code
   mit Chris klären, wie A und B angesichts des uncommitteten A-Stands getrennt werden.
5. B umsetzen und Backendtest, Review, Browser 1280/390 px sowie Paketbuild abschließen. Erst
   danach C (Partnerablauf und Nachweis) mit P4 und den Statusübergängen planen, dann D (Mail).
   Firmenfreigaben Q8/P2/P4, P1/P3/BP und produktive Herkunft bleiben separat offen. Kein B-09- oder
   Bonus-Implementierungsauftrag aus dieser Übergabe ableiten.

### Geplanter Agenteneinsatz und tatsächliche Arbeit an A

Die [Modellmatrix und Ownership](AUFGABENPLAN_2026-12.md#modell--und-aufgabenverteilung-für-die-nächsten-pakete)
ist verbindlicher Ausgangspunkt für die nächste technische Sitzung (globale AGENTS.md-Regeln).
Orchestrator Sol 6.2 Medium, B0-Planung Sol 6.2 High, Plan-/Diff-Review Astra 6.3 Low,
Backend Terra 6.1 High, funktionales Frontend und Capability-Tests Luna 6 High, Securityreview
Astra 6.3 High. Frontend und Backend erst bei stabiler DTO-Schnittstelle parallel bearbeiten;
Tobias verantwortet die visuelle Gestaltung. Eine Person/ein Agent je Schreibbereich.

Abgeschlossen in A: Sol-Planungsagent hat die bestätigten Entscheidungen und OpenSpec-5.5
ausgearbeitet; Terra-Implementierungsagent hat die drei Bestelleinstiege und Fallanlage
angeschlossen; Luna-Testagent hat die Service-Integrationstests erstellt; Astra-Plan-/Diff- und
Securityreviews haben insbesondere Sperrreihenfolge, detached Partner, Aktivitätsprüfung und
öffentliche Shop-Fehlerantwort geprüft. Der Orchestrator hat echte REST-Testwege, Rollback,
Reassign/Loss, zusätzliche Mandanten-/Paralleltests, Reviewfixes, Gesamttests und Kontextupdates
abgeschlossen. Keine offenen A-Implementierungsbefunde. Der zusätzliche Übergabereview für B
scheiterte am Modelllimit; der unabhängige B0-Planreview ist künftig noch durchzuführen.

### Offene Changes, verifiziert am 22.12.2026

| Change | Stand | Nächster Schritt / Eigentümer |
|---|---:|---|
| `add-customer-instruction-process` | 35/41 | Chris: A bis D gemergt (#119), 2.5 umgesetzt, Blick von Tobias offen. 5.2 und 2.2 warten auf produktive Abstimmung. |
| `add-partner-training-model` | 16/18 | Chris/Firma: 4.3/4.5, akzeptierte Besitzbelege und Wiederfreigabe klären; Pilot bereits umgesetzt. |
| `unify-shop-publication` | 21/21 | Tobias: vollständig laut OpenSpec; Status/Archivierung mit ihm abgleichen. |
| `send-order-emails` | 5/6 | Echte Empfänger und abschließender Zustellnachweis nach Freigabe. |
| `decouple-partner-number-from-login` | 0/4 | Wartet auf BMD-Daten/Formatregeln. |
| `complete-thesis-documentation` | 4/6 | Tobias prüft UI-Texte/Screenshots, Chris und Tobias bestätigen gemeinsam die fachliche Vollständigkeit. |

**Lokal reproduzieren:** Testport 8091, Projekt-JDK 21. Der Sandbox-Exportabbruch (vgl. oben)
wurde mit freigegebenem Lauf außerhalb der Sandbox gelöst; beim nächsten Problem den tatsächlichen
Fehler neu diagnostizieren. Die vollständige Testsuite zählt 613, Package lief danach mit
`-DskipTests`. `graphify`-Codeindex ist seit A aktualisiert. Die semantische Dokumentextraktion
für die neue Übergabe steht noch aus, weil das konfigurierte lokale Modell `qwen2.5:14b` nicht
installiert ist. Die aktuellen Quellen direkt lesen. Kein Live- oder Browsernachweis für A nötig,
weil A ausschließlich Backend und interne Testbestellwege betrifft; B hat eine Browserabnahme.
WorkAddict ist bis zur A-Abnahme aktualisiert, Freigabe-Wartezeit wurde ausgeklammert. Weitere
Projektzeit bei Arbeitsende nach Abgleich der vorhandenen Einträge erfassen. Die Übergabedoku
und Modellzuordnung wurden am 22.12. nochmals aktualisiert; Markdown-Ziele, OpenSpec und
Whitespace geprüft. Der bisherige A-Prüfstand bleibt maßgeblich.

## Stand 21.12.2026 — vorheriger Stand

**Neustart.** Auf `feat/instruction-order-source` liegt die Umsetzung von A lokal und
uncommittet auf dem Planungscommit `7cfd1723`. Chris hat Commit, Push und Merge zurückgestellt.
Zuerst `git status -sb`, `git stash list`, `openspec list` und `git diff` prüfen.
Den Arbeitsstand erhalten. Kein Branchwechsel, Stash oder Veröffentlichen ohne neuen Auftrag.
`prompt-register.md`, private Dateien, Stashes und lokale Hilfsdateien unangetastet lassen.

**Zuerst A vollständig anbinden, erst danach B beginnen.** Der Testzugang ist fertig.
Der automatische Aufruf aus dem echten Bestellablauf fehlt. Nächste Schritte in
[Aufgaben 5.2 und 5.5](../openspec/changes/add-customer-instruction-process/tasks.md)
und im [A–D-Plan](AUFGABENPLAN_2026-12.md#4c2--reihenfolge-a-bis-d):

**Planreview der nächsten Anschlussstufe, 21.12.2026:** Die drei Bestellwege verwenden
`OrderService.createOrder`. Der ergänzte technische Plan steht in `design.md`, einschließlich
Sperrreihenfolge vor dem ersten Fremdschlüssel-Flush und getrennten Kennungen für die drei
Testquellen. Chris' Auswahl zu Auslöser/Bestellwegen, bestätigten Einzelartikeln, Nullrabatt,
P2 und lokaler Änderung des Bestellcodes steht aus. Vorab erneut 16/16 Einschulungstests,
strikte OpenSpec-Validierung und `git diff --check` erfolgreich. WorkAddict-Planungsblock
eingetragen. Kein neuer Implementierungsstand seit dieser Prüfung.

1. Mit Tobias den Auslöser, die Bestellwege, die Herkunft der Leistungskennung und die
   Zuständigkeit für den Aufruf festlegen. Vor Änderungen an seinem Bestellcode abstimmen.
2. Q8, P2, Nullrabatt sowie die Behandlung alter und unvollständiger Positionen klären.
   Bei fehlenden Entscheidungen Chris per Auswahlfenster fragen. Pilotannahmen nicht als
   Firmenfreigabe verwenden.
3. Nach Freigabe den echten Bestellpfad lokal mit Testdaten durchspielen. Von der
   Bestellung bis zur Zuteilung prüfen, einschließlich Ausschlüssen, Rollback, Wiederholung,
   paralleler Verarbeitung und Mandantentrennung. Erst nach dieser Abnahme B beginnen.
4. Empfehlung zur gesonderten Freigabe: Produktivbetrieb erst einschalten, wenn die Firma
   Fälle über B sehen und bearbeiten kann. Bis dahin keine automatischen echten Fälle.
   Danach C (Durchführung und Nachweis), D (Mail) und gemeinsamer Test mit Tobias.

**Ausgangsstand vor A** war `02ffb96d` mit #116–#118. Gemergt sind Nachweise (#93/#94), Export Partner und Artikel (#95),
Landingpage-Archiv (#96), Schulungen Teil A (#97), Bestellbestätigung (#98), 2T.a (#99),
2T.b Bestellsnapshots (#100) und 3T Firmenübersicht (#101). Siehe [Aufgabenplan](AUFGABENPLAN_2026-12.md).

- **3C.2** und Reviewkorrekturen (#102/#103) gemergt und deployed. Live-Export am 17.12.
  mit dem Firmendemokonto geprüft. 12 Treffer, mit Partnerfilter 2, mit Shopfilter 0, je 19 Spalten.
- **4C/4T** zuerst die [Abstimmung im Aufgabenplan](AUFGABENPLAN_2026-12.md) lesen.
  [Fragen mit Antwortfeldern](../Documentation/Fragen_an_die_Firma.md) und
  [vorläufige Annahmen in A-12](../Documentation/Abweichungen_Pflichtenheft.md) gemeinsam prüfen.
  4C Teil A und Doku 3.2 sind gemergt. 4C B1 ist gemergt und live (#104). B2 ist live (#106). Firmenfreigabe offen. Prüfungen in [tasks.md](../openspec/changes/add-partner-training-model/tasks.md). 4C.2 läuft unter `add-customer-instruction-process`. Der interne Pilot mit Fall, Zuteilungshistorie und synthetischer Bestätigung ist gemergt (#107). Die echten Integrationen bleiben offen. Chris hat den [Pilotumfang](../Documentation/Prueffaelle_Einschulung.md) festgelegt. Firmenfreigaben und technische Übergabe bleiben offen. Die beiden Artikelmerkmale sind im Import und Export gemergt (#109).
- **4T.1 und 4T.2** sind gemergt (#110, #111). Die Firmenfragen A-13 und A-14 stehen bereits
  in der gemeinsamen Liste. #115 enthält die erneute Berechtigungsprüfung, das dauerhafte Ergebnis
  und eine separate Korrektur. Den Abruf mit Tobias testen.
- **Change A** auf `feat/instruction-order-source` ergänzt die interne Prüfung und Anlage für
  gespeicherte Testpositionen. Geprüft mit 16 gezielten und 601 Pakettests, alle grün.
  Der Verkäufer wird nach der Sperre erneut geladen. Die Kennung `stored-test:` dient nur dem Test. Vor Aktivierung
  Q8, P2, Herkunft der Leistungskennung und Bestellwege mit Firma und Tobias klären.
  Siehe [Aufgaben 5.2–5.5](../openspec/changes/add-customer-instruction-process/tasks.md).
  Keine echte Bonusbuchung vor Klärung von P1 und P3.

## Stand 10.12.2026 — vorheriger Stand (1C und 2C.1 live)

**Nächste Aufgabe:** 2C.2 „Nachweise durch die Firma hochladen und einem Partner zuordnen“ (Punkt 12),
danach 4C nur planen. Reihenfolge, Status und Abhängigkeiten: [AUFGABENPLAN_2026-12.md](AUFGABENPLAN_2026-12.md).
Arbeitsweise wie bei 1C/2C.1: OpenSpec planen → Codex adversarial-review (Plan) → umsetzen → Tests →
Generalprobe Upgrade/Rollback bei Schemaänderung → Codex-Review (Code) → archivieren → PR. Mergen nur auf Ansage.

**Seit 23.11. live auf paportal.at (alle VM-geprüft, Summen/Provisionen vorher = nachher):**
- PR #86 Präsentation überarbeitet (Feedback 16.11.); Stoppuhr-Probe noch offen.
- PR #89 `extend-article-master` (1C): Netto-Stammwert mit 4 Nachkommastellen, Brutto abgeleitet; Preiszone AT
  Pflicht, DE optional (19/7/0), Bestellungen immer AT; BMD-Artikelnummer (eindeutig je Firma, vorläufig `PAPO-<id>`);
  PP/QP, Produktgruppe A–E, Fachbereich-Katalog unter „Kategorien verwalten“; Summen bleiben aus Brutto abgeleitet.
  Abweichung A-04. Auf der VM: 10 Artikel mit `PAPO-`-Nummern, noch keine Fachbereiche.
- PR #90 (Tobias) Quick-Fixes inkl. Partnerdialog in Schritten.
- PR #91 `extend-partner-master-data` (2C.1): Partner = Anrede, Titel vorne/hinten, Vor-/Nachname (Pflicht) +
  optionaler Firmenname; ein Anzeigename überall; **alle Adressen mit einem Feld „Straße und Hausnummer“** (Partner,
  Endkunden, Shop-Kasse, Shop-Konto). Bestehende Partner: Firmenname = Nachname bis zur Bearbeitung (Vorname fehlt,
  wird beim Speichern verlangt). Rollback-SQL in `docs/DEPLOYMENT.md`. Tobias über Adressänderung für 2T informieren.

**Lokale Umgebung / Stolpersteine:**
- Tests immer `cd backend && ./mvnw package -Dquarkus.http.test-port=8091` (8081 belegt der lokale Keycloak;
  sonst 401-Fehler). Stand: 390/390 grün.
- Lokaler Keycloak (Container `papo-keycloak`) braucht ggf. `kcadm … update realms/<realm> -s sslRequired=NONE`
  für `master`, `partnerportal`, `papo-shop` (am 04.12. gesetzt).
- Generalprobe: Skripte lagen im Session-Scratchpad; Vorgehen in den archivierten Changes
  (`2026-12-04-extend-article-master/design.md` D10, `2026-12-10-extend-partner-master-data/tasks.md` 2.3).
- CI-Image-Build kann am Maven-Download scheitern → `gh run rerun <id> --failed` (10.12. so passiert).

**Offene OpenSpec-Changes:** `add-public-landing-page` 27/29 (9.2 optional), `send-order-emails` 5/6 (echte
Empfänger), `decouple-partner-number-from-login` 0/4 (BMD-Daten), `complete-thesis-documentation` 4/6.

**Lokal nicht committet (Chris):** `git stash list` → `stash@{0}` „lokal: .agents + prompt-register vor Merge #91“
(eigene Fassungen von `.agents/skills/*` und `prompt-register.md`; `main` hat inzwischen andere `.agents/skills`).
Ungetrackt: `output/playwright/*`, `offeneFragen.txt.save`.

**Vor echten Daten** zusätzlich: `PAPO-`-Artikelnummern durch BMD-Nummern ersetzen; Vornamen der migrierten Partner nachtragen.
Echte AGB und Widerrufsbelehrung im Firmenprofil hinterlegen (sonst Platzhalter-Hinweis in Bestellübersicht,
Rechtstext-Seite und Kundenmail; `order-confirmation-with-legal-consent`).

## Stand 23.11.2026 — vorheriger Stand (Firmen-Rückmeldung ausgewertet)

**Lokale Umgebung ist komplett heruntergefahren** (Chris braucht CPU für anderes): alle
Docker-Container gestoppt, Docker Desktop beendet, kein Backend/Frontend-Server läuft. Vor jeder
lokalen Arbeit/Playwright-Prüfung zuerst wieder hochfahren (Details `docs/SETUP.md`):

1. Docker Desktop starten (`open -a Docker`), warten bis `docker info` antwortet.
2. Im Repo-Root: `docker compose up -d` (Postgres + Keycloak + Mailpit). Achtung Port 5432:
   alte Fremd-Container (`my_postgres`, `case-claused-*`, `keycloak`, `native_backend`) **nicht**
   starten, die gehören zu anderen Projekten.
3. `cd backend && ./mvnw quarkus:dev`
4. Zweites Terminal: `python3 tools/dev_frontend_server.py` → http://localhost:3000
Tests brauchen das alles nicht (`./mvnw test` nutzt Dev Services).

**Seit 31.10. gemergt und live (PR #75–#84):** Shop-Changes von Tobias (Design-Assistent, Templates,
Anfragen, Gast-Checkout, Rechtstexte/Einwilligung, Statistik, Kundenkonten) und `add-article-tax-rate`
(alle am 02./03.11. archiviert), öffentliche Landingpage (PR #83), Besprechungsprotokoll 16.11. (PR #84).

**Offene OpenSpec-Changes:** `add-public-landing-page` 27/29 (9.2 optional Rechtstexte gegenlesen,
9.3 VM-Prüfliste nach Deploy), `send-order-emails` 5/6 (wartet auf echte Daten),
`decouple-partner-number-from-login` 0/4 und `add-unique-bmd-article-number` 0/6 (BMD-Daten),
`complete-thesis-documentation` 4/6.

**Neu: Firmen-Rückmeldung zum ersten Test (03.11., bei Chris 22.11.).** Vollständige Auswertung mit
Ranking und Code-Befund: [FIRMENFEEDBACK_2026-11-03.md](FIRMENFEEDBACK_2026-11-03.md). Originale
(Test-/Änderungsliste Punkte 1–17, Gesamtpflichtenheft V1.2.SH vom 07.08.2026, Mail-Notiz) nur lokal
in `private/firmenfeedback-2026-11-03/` (gitignored, Repo ist **öffentlich** → Firmenname, Personen,
Provisionssätze nie committen). Kernaussagen:
- Firmen-Priorität jetzt: **DOI-Verfahren**, **vollständige Artikelstammdaten** (BMD-Nr., PP, QP,
  AT/DE-Preise, MwSt 20/10 AT + 19/7 DE), **Provisionsgrundlagen** (PP-basiert, Karrierestufen,
  Einschulungsbonus); dazu Partnerfelder (Anrede, Titel, Vor-/Nachname getrennt) + UID optional.
- Gesperrte Entscheidungen „Provision = ein `commissionPercent`“ und „Kunde: Pflicht nur Nachname +
  Adresse“ sind fachlich überholt → mit Chris neu beschließen, bevor geplant wird.
- Partnerwebsite: kein freier Baukasten mehr gewünscht; fertige Seite, Partner pflegt nur Bild,
  Kontakt, Begrüßungstext, jede Änderung mit Freigabe durch die Firma. Tobias informieren.
- Besprechung 16.11. ergänzt: Partner-Eigenbestellung bei jedem Partner automatisch anlegen (zu Punkt 1).

**Nächster Schritt (Vorschlag, Chris bestätigt):**
1. Quick-Fix Punkt 2 (Dialog transparent: `var(--surface-primary)` → `var(--bg-surface)` in
   `frontend/src/styles/base.css` ~2208), Punkt 10 (UID im Formular optional prüfen), Punkt 7
   (gewählten Zeitraum an der Karte „Top-Endkunden“ anzeigen) — ein kleiner Change/PR.
2. Antwort an die Firma (Stichpunkte im Feedback-Dokument) mit Chris abstimmen, Versand über Prof. Hammer.
3. OpenSpec-Proposals in dieser Reihenfolge: DOI + Ermächtigung → Bestell-Checkboxen/AGB →
   Artikelstamm (mit `add-unique-bmd-article-number` zusammenführen) → Partner-Stammdaten → Provision
   (erst nach gemeinsamem Termin mit der Firma). Pro Feature ein Change.
4. Scope mit Team + Prof. Hammer klären: was gehört noch in die Diplomarbeit.

**Lokal nicht committet (gehört nicht zu diesem Handoff, Chris fragen):** gestagte
`.agents/skills/*` und `Documentation/KI-Nachweise/prompt-register.md`, ungetrackte
`output/playwright/*`-Screenshots, `offeneFragen.txt.save`.

## Stand 31.10.2026 — vorheriger Stand (Handoff-Liste abgearbeitet)

**Live auf paportal.at (alles geprüft):**
- Mandantenfähigkeit A+B archiviert (PR #66/#71/#72). Firma 1 „Huemer GmbH“ (`company-demo`,
  `partner-demo`), Firma 2 „Testfirma Zwei GmbH“ (`company-zwei`, `partner-zwei` → Partner `P-1002`;
  Zufallspasswörter in Vaultwarden, standen aber im Chatprotokoll → vor echten Daten rotieren).
- Backup: Cron `0 3 * * *` auf der VM läuft (erste Dumps 31.10. 03:00). `backup.log` bleibt bei Erfolg
  leer; Kontrolle über das Datum der neuesten `*.dump`.
- Bestell-E-Mails: SMTP `mail.paportal.at:465` (TLS, STARTTLS aus), Login = Absender
  `no-reply@paportal.at`, `PAPO_MAIL_REDIRECT_TO` = Chris' HTL-Postfach. Firmenprofil Firma 1:
  „E-Mail für Bestellhinweise“ = `test@paportal.at`. Testbestellungen 301/351/401/402 zugestellt
  (Partner + Firma). Details `docs/DEPLOYMENT.md` „Bestell-E-Mails“ (PR #73).

**Entscheidung Chris (31.10.):** Echte Empfänger erst, wenn echte Daten kommen; bis dahin nur Demos,
Umleitung bleibt an. `send-order-emails` bleibt deshalb 5/6 offen (nur 4.2-Entscheidung fehlt).

**Vor echten Daten (Checkliste):** Demo-Logins deaktivieren, Hinweis „Passwort = Benutzername“ auf der
Login-Seite entfernen, Passwörter `company-zwei`/`partner-zwei` rotieren, Umleitung abschalten
(`PAPO_MAIL_ALLOW_REAL_RECIPIENTS=true`), echte Firmenadresse im Firmenprofil, dann
`send-order-emails` archivieren. Drei GitHub-Tokens im KI-Roharchiv widerrufen (seit 16.10. offen).
Vorläufige Artikelnummern `PAPO-<id>` durch echte BMD-Nummern ersetzen (`extend-article-master`).

**Nächster Arbeitsblock (Kandidaten):** `add-article-tax-rate` 0/17 (Chris übernimmt, sobald Tobias
bestätigt; Voraussetzung für `add-shop-guest-checkout`). Sonst wartet alles auf Externe: BMD-Daten
(`decouple-partner-number-from-login`, `add-unique-bmd-article-number`), Thesis-Abnahme
(`complete-thesis-documentation` 4/6), Tobias' Shop-Changes. Tobias hat am 31.10. eine Kurzinfo zu
Mandantenfähigkeit/Mail/Backup bekommen (Shop-Code muss Firmendaten über die Firma des Partners lesen).

## Stand 30.10.2026 (Nachmittag) — Mandantenfähigkeit komplett, archiviert

**Erledigt:** Release B (PR #71, contract-Migration, `singletonKey` und `PAPO_MAIL_COMPANY_RECIPIENT`
entfernt) live; Firma 2 „Testfirma Zwei GmbH“ mit `company-zwei`/`partner-zwei` (Zufallspasswörter →
Vaultwarden) angelegt, Partner `P-1002` in Firma 2 an `partner-zwei` gebunden, Trennung live mit echten
Tokens geprüft. `add-company-tenancy` archiviert (`openspec/changes/archive/2026-10-30-add-company-tenancy/`).

**Als Nächstes:** 1. Backup-Cron auf der VM einrichten (`backup.sh` liegt jetzt in der gefixten Fassung
dort; Zeile aus docs/DEPLOYMENT.md „Backups“). 2. `send-order-emails` 4.2: Firmen-E-Mail im Firmenprofil
eintragen, Testbestellung, dann archivieren. 3. Vor echten Daten: Demo-Logins deaktivieren, Hinweis
„Passwort = Benutzername“ auf der Login-Seite entfernen, Passwörter von `company-zwei`/`partner-zwei`
rotieren (standen im Chatprotokoll).

## Stand 30.10.2026 (Vormittag) — Release A live, company-demo gebunden

**Erledigt 30.10.:** VM-Backup manuell erstellt (`deploy/backup/*-20261030-013703.dump`), PR #68
(Backup-Fix) und PR #66 (Release A) gemergt und deployt, `company-demo` (Keycloak-ID `3755bf72-…`)
an Firma 1 „Huemer GmbH“ gebunden (Provisionierungsskript, COMMIT). Firmenpostfach existiert noch
nicht → „E-Mail für Bestellhinweise“ im Firmenprofil leer; Chris trägt es später im Portal ein
(nicht mehr in `.env.prod`). Punkte 1–3 unten sind damit erledigt bis auf Backup-Skript auf die VM
kopieren + Cron einrichten.

**Ursprüngliche Reihenfolge (Stand 29.10.):**
1. **Backup auf der VM** (Chris). `backup.sh` brach ab (`.env.prod` Zeile 11 mit Sonderzeichen,
   Skript las die ganze Datei per `.`). Fix = PR #68 (`fix/backup-env-parsing`, liest nur `DB_USER`).
   Es gibt **kein** `backup.log` → der nächtliche Cron war nie eingerichtet; es existieren keine
   regelmäßigen Backups. Nach Merge #68: Skript per scp auf die VM, Cron laut docs/DEPLOYMENT.md
   „Backups“ einrichten.
2. **PR #66 mergen** = Release A (expand) von `add-company-tenancy` (Branch
   `feat/company-tenancy-release-a`, main inkl. Tobias' PR #67 eingemergt, 263/263 Tests grün).
   Merge deployt sofort; danach bekommen Firmenbenutzer 403 bis zur Bindung.
3. **Direkt danach `company-demo` binden** (DEPLOYMENT.md „Mandantenfähigkeit“, Schritt 3):
   Keycloak-ID von `company-demo` kopieren, `deploy/tenancy/provision-company.sql` per scp auf die VM,
   im Postgres-Container mit `subject`, `company_id` (aus `select id, businessname from companyprofile`)
   und `operator` ausführen, als `company-demo` anmelden und prüfen.
4. **Erst danach Release B** (Task 3.4 in `openspec/changes/add-company-tenancy/tasks.md`): eigener
   Branch/PR — `contract()` (NOT NULL, alte Unique-Constraints `partner.partnernumber`,
   `article_categories.normalized_name`, `companyprofile.singletonkey` per `pg_constraint` droppen,
   `singletonkey` nullable), Entity ohne `singletonKey`, `papo.mail.company-recipient` entfernen,
   Kompatibilitätscheck A-Image auf B-Schema (gleiches Vorgehen wie bei A: `git archive` + beide JARs
   gegen Scratch-DB). Dann 7.4b (VM, Firma 2 anlegen), 7.5 (Purpose `company-profile`), Archiv.

**Was Release A enthält:** `CompanyLogin` + `security/CurrentCompany`, alle Firmen-Services filtern
nach Firma (fremde IDs 404), `company_id` an Partner/Product/Category/ProductImage,
`CompanyTenancyMigrationService.expand()`, gemeinsame Sperre `LoginSubjectLock`, Mail-Absender/
Empfänger je Firma (`CompanyProfile.orderNoticeEmail`, „“ = bewusst geleert, null = nie gesetzt),
Bilder `private, no-store` + Frontend `cache: "no-store"` + Generationszähler, Testfirma 2
(`company-zwei`/`partner-zwei`, feste Realm-IDs `c0a1d2e3-0000-4000-8000-00000000000{1,2,3}`).
Tests: `business/CompanyTenancyResourceTest`, `CompanyTenancyMigrationTest`, `support/TestCompanies`.
Zwei Codex-Adversarial-Reviews (Spec + Diff) eingearbeitet. Details: tasks.md „Implementation notes“.

**Sonst offen:** `send-order-emails` 4.2 — SMTP auf VM aktiv (Image läuft mit mailer/scheduler),
Testbestellung + Firmen-Empfänger (kommt nach Release A übers Firmenprofil) noch zu prüfen, dann
archivieren. Leitkennzahl Firma = Umsatz bestätigen lassen. Drei GitHub-Tokens im KI-Roharchiv
widerrufen (seit 16.10. offen). Tobias' Branch `docs/impeccable-product-context` kann weg.

**Lokale Umgebung:** Tests mit `./mvnw -o test -Dquarkus.http.test-port=8091` (Dev Services gehen).
Lokaler Keycloak nach `--force-recreate` braucht `kcadm … update realms/partnerportal -s sslRequired=NONE`
(Docker-Desktop-Netz). Ausgabewunsch Chris: kurz, ein Befehl pro Codeblock, Schritte nummeriert
(Plugin `i-have-adhd` installiert, mit `/i-have-adhd` aktivieren).

## Stand 22.10.2026

- `refine-portal-frontend` gemergt (PR #59), live, von Tobias abgenommen und archiviert
  (`openspec/changes/archive/2026-10-22-refine-portal-frontend/`, Spec `portal-visual-design`).
  Designentscheidungen 1B 2C 3C 4B 5C 6C + Desktop-Listen stehen in `DESIGN.md`.
- PRODUCT.md aus Chris' und Tobias' Fassung zusammengeführt (PR #60, von Tobias bestätigt);
  Tobias' Branch `docs/impeccable-product-context` ist damit erledigt und kann gelöscht werden.
- Leitkennzahl Firmen-Dashboard = Umsatz (Vorschlag, Chris bestätigen lassen).
- Nächster Kandidat: `add-article-tax-rate` (0/17, spezifiziert von Tobias, kein Code). Chris will
  ihn übernehmen; Tobias' Rückmeldung, ob er schon angefangen hat, steht aus. Er ist Voraussetzung
  für `add-shop-guest-checkout`. Übrige offene Changes warten auf Externe (SMTP, BMD-Daten,
  Thesis-Abnahme) oder gehören Tobias (7 Shop-Changes).

## Stand 16.10.2026 — vorheriger Stand

**Live auf paportal.at (main, alle Deploys grün, live geprüft):**
- B-08 Firmen-Trendpfeile (archiviert), Zeitraum-Presets/Partner-Navigation/Endkunden bearbeiten (12.10.-Feedback).
- B-04 `send-order-emails` 5/6: Outbox, Retries, Firmen-Statusansicht. Auf der VM **aus**
  (`PAPO_MAIL_ENABLED=false` in `~/papo-deploy/.env.prod`, Compose schon aktualisiert).
  Offen Task 4.2: SMTP-Daten neu von Herrn Bachl (Vaultwarden-Links waren abgelaufen) +
  Testpostfach (z. B. test@paportal.at) → Schritte in `docs/DEPLOYMENT.md` „Bestell-E-Mails“;
  immer mit `PAPO_MAIL_REDIRECT_TO`, Absender `no-reply@paportal.at` (SPF/DMARC gesetzt).
- OIDC-Login-Bindung Release A+B (archiviert): Partner nur noch über `PartnerLogin`
  (Firmen-Dialog „Logins“); `partner-demo` ist auf der VM verknüpft.
- Kategorie nur noch als Katalog-Referenz (archiviert, Migration und Alttext entfernt).
- Ponytail-Audit (−770 Zeilen, Plan: `openspec/PONYTAIL_AUDIT_2026-10-15.md`).
- KI-Register repariert (PR #48): 74 Zeilen; Tool behält archivierte Sitzungen.

**Nächster Arbeitsblock (Chris):** `refine-portal-frontend` (impeccable, „Verfeinerung +
Akzente“, Tobias hat zugestimmt). Start: impeccable `init` → PRODUCT.md, `document` → DESIGN.md
aus `Design/` (Tobias' System), beides Tobias zeigen, dann Tasks top-down; Shop-Dateien nicht anfassen.

**Tobias' Changes (nicht anfassen):** add-partner-shop-foundation, add-shop-page-renderer und add-shop-builder-editor (alle archiviert),
add-shop-templates, add-shop-design-assistant, add-shop-inquiries,
add-article-tax-rate, add-shop-guest-checkout, add-shop-legal-consent, add-shop-statistics,
add-shop-customer-accounts. Entscheidungen: `Specification/ENDKUNDENSHOP_DECISIONS.md`.

**Wartet auf Externe:** `decouple-partner-number-from-login` 0/4 und
`add-unique-bmd-article-number` (BMD-Beispieldaten), `complete-thesis-documentation` 4/6
(Abnahme Tobias/gemeinsam), B-07/B-09/B-03 (Firmenregeln).

**Offene Hinweise für Chris:**
- Drei GitHub-Tokens stehen in lokalen Sitzungsprotokollen des privaten KI-Roharchivs →
  widerrufen. Roharchiv **nicht** in Git (README-Regel, Secrets, 396 MB); Alternative
  verschlüsseltes Backup ist angeboten, Entscheidung offen.
- Tobias soll das KI-Tool selbst einrichten (`PAPO_KI_PERSON=Tobias`, `install`, `sync`).
- Lokal: `my_postgres` (anderes Projekt) belegt 5432, Case-Claused belegt 8080 → Tests mit
  `-Dquarkus.http.test-port=8091`, Dev-Backend z. B. auf 8090 + Wegwerf-DB 5433.

**Arbeitsregeln (CLAUDE.md „Git workflow“):** Feature-Branch, lokale Commits je Schritt ohne
Rückfrage; Push/Merge/Deploy nur mit Chris' OK. Keine Worktrees ohne guten Grund. Nach jeder
Arbeit WorkAddict-Einträge (Repo `diplomarbeit-papo/time-data`) und KI-Nachweis
(`tools/ai_evidence_log.py sync` + `enrich`). Ponytail-Stil.

## Stand 14.10.2026 — Besprechung 12.10.2026 umgesetzt

Neuestes Protokoll: `Documentation/Besprechungsprotokolle/Besprechungsprotokoll_12.10.md`
(Prof. Hammer, Chris, Tobias). Präsentationen abgenommen. Daraus am 14.10.2026:

- Umgesetzt und gemergt: PR #37 `apply-dashboard-navigation-feedback`
  (Zeitraum-Presets Woche/Monat/Jahr, Standard Monat, „Gesamter Zeitraum“;
  Partner-Dashboard mit „Letzte Bestellungen“ oben und größerem „Neue Bestellung“;
  Sidebar „Meine Endkunden“/„Meine Artikel“) und PR #38 `edit-partner-end-customers`
  (`PUT /api/partner/customers/{id}`, Bearbeiten-Dialog; Änderungen wirken live
  auch in bestehenden Bestellungen). Beide Changes archiviert unter
  `openspec/changes/archive/2026-10-14-*`. Prüfung: 134/134 Backend-Tests,
  Package, Playwright Desktop/Mobil, `openspec validate --strict`.
- Doku-Sync: `sync-specs-after-meeting-2026-10-12` (Full-Vision-FSD, MVP-FSD-Hinweis,
  Backlog, Handoff, Agentendateien).
- Shop: partnerseitiger Homepage-Baukasten „Mein Webshop“ (Pfad oder Subdomain
  offen). Tobias erstellt Empfehlungen zu den offenen Shop-Fragen und danach die
  Spezifikation; die Fragen gehen per Mail über Prof. Hammer an die Firma. Kein
  Dummy-Shop.
- Datenimport bleibt Dummy bis Firmendaten vorliegen. Firmentermin noch nicht
  vereinbart. „KI einbauen?“ nur Idee ohne Scope. „Adressleiste sichtbar“ ist kein
  Arbeitspunkt (Prof. Hammer wollte nur die URL sehen).
- Zeiterfassung: WorkAddict (Daten im Repo `diplomarbeit-papo/time-data`);
  Chris' Einträge bis 14.10.2026 nachgetragen, Uhrzeit des Meetings 12.10. geschätzt.
- 15.10.2026: OIDC-Identity-Grundlage als eigener Change
  `bind-partner-login-to-oidc-subject` spezifiziert (Tabelle `PartnerLogin`,
  Subject-Auflösung, Firmen-Dialog „Logins“, Release A mit Übergangs-Fallback,
  VM-Bindung, Release B ohne Fallback). `decouple-partner-number-from-login`
  enthält nur noch den BMD-Nummern-Teil und wartet auf BMD-Beispieldaten.
- Nächster technischer Block für Chris: `bind-partner-login-to-oidc-subject`
  Release A umsetzen (Tasks 1–3), danach VM-Bindung und Release B.
- 15.10.2026 umgesetzt (lokal, noch nicht committet): B-08 `add-company-dashboard-trends`
  (archiviert) und B-04 `send-order-emails` 5/6 (Outbox, Retries, Firmen-Statusansicht,
  Versand standardmäßig aus, Umleitung erzwungen; Mailpit im dev). Prüfung: 153/153
  Backend-Tests, Package, Playwright Desktop/Mobil, Mailpit mit allen vier Mail-Typen,
  zwei Codex-Reviews eingearbeitet. Offen (Task 4.2): SMTP-Daten von Herrn Bachl (per
  Vaultwarden-Links an Chris, nicht im Repo) auf der VM eintragen, mit Testpostfach-
  Umleitung prüfen; Chris entscheidet über Abschluss-Mail bei „Abgeschlossen“ und
  Firmen-Empfängeradresse; Aufbewahrungsregel vor echten Kundendaten.
  Update 15.10. nachmittags: Entscheidungen übernommen (neutrale Abschlussmail aktiv,
  Funktionspostfach, 90-Tage-Adresslöschung bei fehlgeschlagenen Mails, Absender
  no-reply@paportal.at; SPF/DMARC für paportal.at sind gesetzt). Die Vaultwarden-Links waren
  abgelaufen → SMTP-Daten neu anfordern. VM: `docker-compose.prod.yml` aktualisiert
  (Backup `.bak-20261015-1558`), Mail-Variablen in `.env.prod` mit `PAPO_MAIL_ENABLED=false`.
- `bind-partner-login-to-oidc-subject` Release A umgesetzt (6/8) auf Branch
  `feat/bind-partner-login-to-oidc-subject` im Worktree `../papo-oidc`: 144/144 Tests,
  Upgrade-Check mit schema update, Browser-Check, Codex-Review eingearbeitet. Offen: Deploy,
  VM-Bindung (docs/DEPLOYMENT.md „Partner-Login binden“), danach Release B.

## Aktiver Gesprächsfaden — Teamprovision für Partner-Mitarbeiter

Chris hat ein gemeinsames Provisionsbudget bestätigt: Verkäufer, Team und Bonus
teilen höchstens die bestehende Partnerprovision. Standard bei Verkäuferzuordnung
ist 100 % Verkäufer; zunächst nur interne Zuordnung/Anzeige, keine beschlossenen
Mitarbeiteransprüche oder Auszahlungen. Team besteht aus Mitarbeitern derselben
Partnerfirma, ohne untergeordnete Partnerfirmen oder Schulungen. Zahlung bleibt
getrennt von Erfüllung, Regeln/Zuordnungen auditiert, Historie unverändert.

Chris akzeptiert die Empfehlungen als **Planungsrichtung**, nicht als
Firmenfreigaben. Vorschlag für erste Version: Zuordnung/Geldwerte und getrennte
Zahlungserfassung; Punkte/Karriere nach eigenständigem Nutzen, Bonus nach Regeln.
Ein Team, Gleichverteilung und Regelstand bei Erstellung sind akzeptierte Vorschläge;
Empfänger, Stichtag, konkrete Rechte, Geldbasis und Abrechnung bleiben Firmenfragen.

**Nächster Gesprächsschritt:** Am **07.10.2026** möchte Chris mit dem Lehrer einen
Firmentermin vereinbaren, nicht bereits die Firmenbesprechung durchführen.
Ein tatsächlich vereinbarter Termin oder ein neues Gesprächsprotokoll ist noch
nicht bestätigt (Stand 12.10.2026: Firmentermin weiterhin offen).
[TEAM_COMMISSION_DISCOVERY.md](TEAM_COMMISSION_DISCOVERY.md) enthält bestätigte
Nutzerentscheidungen, akzeptierte Planungsempfehlungen, acht verbleibende
Firmenfragen, unverbindliches Rechenbeispiel und Risiken. Bereits beantwortete
Nutzerfragen nicht erneut stellen. B-09 bleibt nicht implementierungsreif;
kein neuer OpenSpec-Change und keine Anwendung implementiert.

**Technischer Ist-Stand:** Aktueller Code kennt weder persönliche Partner-Mitarbeiter
noch Zahlungsstatus oder Shop-Affiliate-Zuordnung. Provision wird bei
Bestellerstellung als Partner-Prozentsatz gespeichert. Diese Grenze steht samt
Risiken und Abhängigkeiten im Discovery-Dokument.

## Allgemeiner Stand und Präsentationsvorbereitung

- Git-Prüfung am 07.10.2026 vor diesem Folgecommit: Branch
  `docs/team-commission-discovery-context`, auf `origin/main` fast-forwarded;
  HEAD `7eddc127f31b004051794e752612b1115ebb86fe`. PR #34 ist gemergt.
  Neuester geprüfter Main-Workflow `37385508517`: erfolgreich, SHA `7eddc12`
  (Tests, Paket/Image und Demo-Deployment). Das ist keine neue angemeldete
  VM-/Browserabnahme. Nach Veröffentlichung dieses Updates den neuen PR/Merge
  und dessen Main-Workflow prüfen, nicht diesen Snapshot als aktuell übernehmen.
- Aktive Changes unverändert: Thesis 4/6, Login-Entkopplung 0/6, BMD-Artikelnummer 0/6.
- Chris autorisiert am 07.10.2026 ausdrücklich Commit/Push/Merge der aktualisierten
  Kontextdateien und beiden Präsentationen.
  Bestehende Graphify-Vorarbeiten bleiben unverändert lokal; kein pauschales
  Publizieren fremder Änderungen oder temporärer Testbilder. Ein Main-Merge löst
  bestehende Demo-CI/CD aus; keine Freigabe für echte Firmendaten.
- Präsentationsinhalte für den Lehrertermin sind in
  [PROJEKTSTAND_2026-10-06.md](../presentation/PROJEKTSTAND_2026-10-06.md)
  dokumentiert: umgesetzt / Produktrichtung / Firmenfragen getrennt. Auf Chris'
  Folgeauftrag sind zwei gekürzte reveal.js-Decks entstanden:
  [Projektüberblick](../presentation/mvp-deck/index.html) mit 13 Folien und
  [Sprint-Update](../presentation/sprint-deck/index.html) mit 8 Folien statt
  zusammen 35. Keine Zeiterfassung; die acht B-09-Fragegruppen stehen auf den
  Sprintfolien 6/7. Tobias' Theme und bestehende Aufnahmen bleiben erhalten.
  Veröffentlichung dieser Folgearbeit über PR #35 mit dem Titel
  `docs: publish split presentations and session context`; PR #34 betrifft nur
  den zuvor gemergten Entscheidungsstand. Der Sprint-Inhaltsstand bleibt bewusst
  06.10.2026; die Übergabe ist vom 07.10.2026. Inhaltscommit: `67a5acf`.
  Merge-/CI-Status von PR #35 und den neuesten Main-Workflow beim Start prüfen.
- Prüfung der Decks am 06.10.2026: 13 + 8 Folien, acht B-09-Fragegruppen,
  Desktop 1280 × 720 und Mobil 390 × 844 ohne Überlauf, Navigation/Bilder und
  Inline-Skripte geprüft. Keine externen Requests oder JS-Laufzeitfehler.
  Direkte `file:`-Navigation war toolgesperrt; keine neue Live-Anwendungsabnahme.
- Keine neue B-09-Implementierungsfreigabe. Als nächster unabhängiger technischer
  Plan eignet sich die OIDC-Identity-Grundlage; vor Code eigener geprüfter Change.
  B-08 ist unabhängig planbar, B-04 braucht SMTP/Testempfänger. Die konkrete
  Account-Verwaltung braucht Erst-/Letzter-Admin, Recovery und Rechte-Matrix.
  BMD-Artikelnummern warten auf anonymisierten Export/Feldregeln. B-06/B-07
  brauchen Firmen-/Schulfreigaben; B-07 zuerst Abrechnung, Bank separat später.

## Wichtiger Wiedereinstieg — Deployment abgeschlossen

PR #31 (`6853e78`, Health-Check und Rollback) und PR #32 (`711d8f2`, Spec-Sync
und Archivierung) sind gemergt. Der Health/Rollback-Change
`verify-deploy-health-and-rollback` liegt in
`openspec/changes/archive/2026-09-28-verify-deploy-health-and-rollback/`.
Der Gateway-Hardening-Change wurde in dieser Session entsprechend Chris'
Scope-Entscheidung abgeschlossen und unter
`openspec/changes/archive/2026-09-28-harden-deployment-gateway/` archiviert;
die `deployment-pipeline`-Capability-Spec ist synchronisiert. Er verlangt keine
weitere Gateway-Prüfung.

Der lokale Gateway-Harness besteht mit **30/30** Prüfungen; Gateway und Harness
bestehen `sh -n`. Der Rollback stellt Backend und Frontend wieder her, erhält den
Recovery-Zustand bis zur bestätigten Bereitschaft und bricht bei wiederholten
TERM-Signalen nicht ab. Health verlangt stabile HTTPS-401-Antworten derselben
Backend-Container-ID, desselben Images und Restart-Zählers. Das Datenbankschema
und Daten werden von diesem Rollback nicht zurückgesetzt.

Die Code-Version aus PR #32 wurde am 28.09.2026 mit Main-Run `36426325791`
(Tests 2:21, Image-Build/Push 1:06, VM-Deploy 0:41) verifiziert. Dabei lief Backend-Image
`ghcr.io/chris-vahram/diplomarbeit-papo-backend:711d8f2a47ddf185423dccb5d363022581ed5a0f`
mit `RestartCount 0`; PostgreSQL, Keycloak und Caddy liefen ebenfalls ohne
Restarts. VM-lokale HTTPS-Prüfung: Frontend `200`, geschützte API `401`, OIDC
Discovery `200`. Deployment und Rollback sind damit für diesen Change erledigt.

## Konkreter nächster Schritt

**Aktive Changes und offene Aufgaben:**

- `complete-thesis-documentation` **4/6**: Tobias prüft Screenshots und Texte
  (2.2); Chris und Tobias bestätigen gemeinsam fachliche Vollständigkeit (3.1).
- `decouple-partner-number-from-login` **0/6**: OIDC-Subject-Bindung und company-
  only Compare-and-Set (1.2/1.3) sind als Identity-Grundlage vom BMD-Beispiel
  trennbar. BMD-Partnernummern und produktive Identity-Migration bleiben separat.
- `add-unique-bmd-article-number` **0/6**: beginnt nach anonymisiertem BMD-Export
  oder verbindlichen Feld-/Normalisierungsregeln.

**Nächste technische Arbeit:** den Identity-Grundlagen-Teil aus
`decouple-partner-number-from-login` in einen eigenen OpenSpec-Change aufteilen.
Zuerst den sicheren Plan für OIDC-`sub`, lokale dev/test-Migration und Tests
festlegen, dann umsetzen. Keine produktive Identitätsmigration ohne geprüften
Daten-/Rollbackplan.

### Einstieg für den nächsten Agenten

Zuerst diesen Prompt vollständig lesen, dann `AGENTS.md`, `CLAUDE.md`, das neueste
Besprechungsprotokoll, FSD, `phase2_backlog.md`, `PRODUCT_COMPLETION_PLAN.md`, die
aktiven OpenSpec-Tasks sowie `docs/CONVENTIONS.md`/`docs/DATA_MODEL.md` prüfen.
Danach `git status --short --branch`, `git log -5 --oneline --decorate`,
`openspec list --json` und den neuesten Main-Workflow via
`gh run list --branch main -L 1 --json databaseId,status,conclusion` verifizieren.
Den Veröffentlichungs-PR dieses Updates über Branch/Titel suchen und dessen
Status prüfen; Git- und CI-Ergebnisse aus diesem Dokument sind datierte Belege.
Anschließend den aktuellen Auftrag beachten: Firmen-/Präsentationsvorbereitung
fortsetzen oder die Identity-Grundlage als separaten OpenSpec-Change planen.
Keine automatische Implementierung allein wegen dieses Handoffs. Vor dem ersten Edit die drei
aktiven Changes samt noch offenen Aufgaben, menschlichen/data gates und Themen
für höheres Reasoning kurz priorisieren; nicht mit einem allgemeinen
„weiter implementieren?“ stoppen.

### Planung mit höherem Reasoning

- **Jetzt erforderlich:** OIDC-Subjektbindung und sichere Migration bestehender
  Demo-/Partner-Identitäten. Vor Code die Vertrauensgrenze, parallele/duplizierte
  Bindungen, Datenmigration und Rollback planen; danach unabhängiger Security- und
  Persistence-Review.
- **Vor Mehrmandantenbetrieb:** Tenant-Grenze über alle Unternehmensdaten,
  tenant-abgeleitete Autorisierung, Cross-Tenant-Negativtests, Datenmigration,
  Admin-Provisionierung und Wiederherstellung zusammen planen.
- **Vor echtem externem Betrieb:** getrennte Staging-Umgebung, Demo-Zugangsdaten,
  Backups und Abnahme-/Rolloutgrenzen festlegen.
- **Erst nach Firmen-/Schulregeln:** B-06 BMD-Synchronisation und B-07 echte
  Banküberweisungen. B-07s erster bestätigter Schritt bleibt Abrechnung/Freigabe/
  Export; Geldbewegungen benötigen einen eigenen Plan samt Autorisierung und
  Fehler-/Abgleichsablauf.

Routineaufgaben wie Screenshotabnahme und BMD-Feldregeln brauchen keine höhere
Reasoning-Stufe, sondern Tobias-/Firmeninput.

**Nicht entschieden:** verbindliche Herbstferien-Abnahmeliste; Firmen-/Schulfreigabe
für B-06 und B-07; BMD-Produkt/API und Export-/Rückkanal; Provisionsformel/
Auszahlungsart; B-03-Schwellen; Teamprovisionsregeln aus
[TEAM_COMMISSION_DISCOVERY.md](TEAM_COMMISSION_DISCOVERY.md); Subdomains;
Firmenbestätigung der Endkundenshop-Entscheidungen; Staging-Infrastruktur.
Endkundenshop (B-01/B-02/B-05): vorläufig am 15.10.2026 entschieden, inklusive
Baukasten „Mein Webshop“ (Protokoll 12.10.) und Changes-Schnitt, siehe
[ENDKUNDENSHOP_DECISIONS.md](ENDKUNDENSHOP_DECISIONS.md); Vorbehalt Firmenmeeting. Der Plan dokumentiert
Empfehlungen, nicht stillschweigende Entscheidungen. Herr Hammer ist Verbindung
zur Firma; nach dem nächsten Termin liefert Chris ein neues Besprechungsprotokoll.
Die öffentliche Website ersetzt keinen technischen BMD-Vertrag.

## Git/Deployment-Grenze

`main` enthält PR #27 (`5fff3b0`), Migrationsfix aus PR #28 (`b5ab7fb`),
Post-Deploy-Handoff aus PR #29 (`19fa02b`), Präsentationsänderung aus PR #30
(`075bd93`), Deploy-Health/Rollback aus PR #31 (`6853e78`) und OpenSpec-/Doku-
Abschluss aus PR #32 (`711d8f2`) sowie Gateway-Abschluss aus PR #33 (`25ce0ee`). Die archivierte Deployment-Spezifikation ist
mit dem Code synchronisiert. Archivdateien
und neuere Spezifikationen aus dem früheren lokalen `main` blieben erhalten.
Der erste Deploy von `5fff3b0` startete das Backend nicht: Die VM hatte den
historischen Demo-Namen „Elektro Huber GmbH“, die Migration erkannte nur
„Huemer GmbH“. Die VM wurde ohne Datenbank-/Volume-Löschung auf das vorige
Image `e63a81d` zurückgestellt. Der enge Fix akzeptiert beide bekannten
Demo-Namen, unbekannte Daten weiter nicht. Der Regressionstest reproduzierte
den Fehler zuerst; danach `./mvnw test` und `./mvnw package` jeweils
**130/130** grün, unabhängiger Java-Review ohne Blocker. `main`-Run
`36115368910` bestand. Live nach Deploy von `b5ab7fb`: Backend `running`,
RestartCount 0, Frontend-Link auf denselben SHA, 3/3 Partner mit Steuerkennung,
1 Firmenprofil; Frontend HTTP 200, geschützte API ohne Login HTTP 401, OIDC
HTTP 200. Noch keine angemeldete End-to-End-Browserabnahme.

**Deploy-Risiko behoben:** Der Gateway meldete beim ersten Versuch „Release
aktiviert“, obwohl der Backend-Prozess danach abstürzte. PR #31 ergänzt
Post-Activation-Health-Check und automatischen Backend-/Frontend-Rollback; der
Live-Deploy von `6853e78` bestätigte den Ablauf.

Der bestehende Keycloak-Produktions-Template enthält **aktive Demo-Konten mit
bekannten Passwörtern**. `SEED_DEMO_DATA=false` deaktiviert sie nicht; eine bereits
importierte Realm wird durch bloßes Code-Deployment nicht zuverlässig aktualisiert.
Chris hat bestätigt: Auf der aktuellen VM liegen **nur Demo-Daten**, und die
Demo-Logins sind aktiv. Damit ist der ausdrücklich freigegebene `main`-Deploy ein
Demo-Deployment, **keine Freigabe für echte Firmen-/Kundendaten**. Vor echtem
Onboarding Demo-Logins deaktivieren, echte Zugänge provisionieren, Staging trennen
und erneut prüfen. Bei bestehenden Company-Profilen bleibt die neue echte
Registerkennung leer; ein Firmen-Admin muss sie vor Profiländerung ergänzen.

## Menschliche Abnahmen

Diese Punkte gehören zu Chris/Tobias bzw. autorisierter VM-Prüfung, **nicht** als
pauschales Aufgabenpaket zum nächsten Feature-Agenten:

1. Tobias liest `docs/UI_UX_DOCUMENTATION.md`, gleicht jeden Screenshot mit UI
   und Beschriftung ab, dokumentiert Abweichungen und bestätigt Task 2.2.
2. Chris + Tobias gehen FR-01–FR-25 und die ergänzenden Changes in
   `docs/REQUIREMENTS_TRACEABILITY.md` gegen FSD, Protokolle und B-01–B-08 durch,
   unterscheiden implementiert/simuliert/offen und bestätigen Task 3.1.
## Jev, Evidence und KI-Nachweis

`@wrtnlabs/evidence` ist nicht installiert: es benötigt Node/npm und Annotationen,
konfligiert mit dem festgelegten PAPO-Stack und ersetzt keine fachliche Prüfung.
OpenSpec/Traceability und `tools/ai_evidence_log.py` bleiben die passenden
bestehenden Mittel. Jev schreibt keinen Code, sondern trifft eng begrenzte
Entscheidungen. `TYPESAFE_API_KEY` war in dieser Session nicht gesetzt; ChatGPT
Plus liefert keinen TypeSafe-Schlüssel. Deshalb wurde kein funktionsloser Jev-
Wrapper eingebaut. Bei einem echten Routingbedarf und sicher bereitgestelltem
TypeSafe-Key kann ein optionaler lokaler Wrapper außerhalb der PAPO-Laufzeit
separat geplant werden; Tests/Git bleiben deterministische Evidenz.

## Verifikation beim nächsten Start

Prüfung dieser Dokumentationsarbeit: `git diff --check`, Markdown-Ziele und
Rechenbeispiel prüfen; die drei aktiven Changes gezielt strict validieren.
Die globale Prüfung `openspec validate --all --strict` meldete am 06.10.2026
11 gültige und 24 fehlgeschlagene Einträge wegen bereits bestehender Purpose-
Platzhalter in unveränderten Capability-Specs. Kein B-09-Spec-Fehler und keine
neue Implementierung; diese allgemeine Spec-Bereinigung bleibt separate Arbeit.

```bash
git status --short --branch
git log -5 --oneline --decorate
openspec list --json
gh pr list --state all --head docs/team-commission-discovery-context --json number,title,state,mergeCommit
gh run list --branch main -L 1 --json databaseId,status,conclusion,headSha
```

Bei Backendänderungen gemäß `AGENTS.md`:

```bash
cd backend
./mvnw test
./mvnw package
```
