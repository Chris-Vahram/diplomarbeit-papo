# PAPO – Aufgabenplan nach Firmen-Rückmeldung

**Stand:** 26.12.2026 (Plan vom 03.12.2026, Status und nächste Arbeitspakete ergänzt). Grundlage: Pflichtenheft der Firma V1.2
(07.08.2026), Test- und Änderungsliste (03.11.2026, Punkte 1–17), [FIRMENFEEDBACK_2026-11-03.md](FIRMENFEEDBACK_2026-11-03.md),
Besprechungsprotokolle 12.10. und 16.11., [Abweichungen_Pflichtenheft.md](../Documentation/Abweichungen_Pflichtenheft.md).
Originale der Firma nur lokal in `private/` (Repo ist öffentlich).

**Vorrang seit 26.12.2026:** Vom Diplomarbeitsumfang her ist die App fertig. Zuerst Doku, Präsentation und Feature-Liste, siehe
[PFLICHTENHEFT_ABGLEICH.md](PFLICHTENHEFT_ABGLEICH.md). Gutscheine, Aktionen und Warenkorbgrenzen (§9) sind die größte Lücke
gegenüber der Firma und bleiben bis zur Klärung unter „Später“.

Erledigt: DOI mit Ermächtigung (Punkt 3), durchsichtiger Dialog (Punkt 2), 0C.1, 0C.2 (Folien; Stoppuhr-Probe offen),
0T (Quick-Fixes, PR #90), 1C (`extend-article-master`, PR #89), 2C.1 (`extend-partner-master-data`, PR #91),
2C.2, 3C.1, 3C.2 und 1T. Bei 4C ist Teil A gemergt. 2T und 3T sind auf origin/main gemergt.

## Lesehilfe

- Zahl = Phase, `C` = Chris, `T` = Tobias. Gleiche Phase `C`/`T` läuft parallel; innerhalb einer Spur `.1`, `.2`, …
- Chris: Artikel, Partner-Stammdaten, Nachweise, Import/Export, Schulungsmodell, Präsentation, Betrieb (VM).
  Tobias: Endkunden, Bestellabschluss und -status, Provision und Eigenbestellung, Partnerwebsite/Shop.
- Jede Aufgabe ab Phase 1 ist ein eigener OpenSpec-Change auf eigenem Branch von `main`.

| ID | Aufgabe | Quelle | Größe | Wer | Voraussetzung | Status |
|---|---|---|---|---|---|---|
| 0C.1 | Landingpage-Prüfliste auf der VM | `add-public-landing-page` | XS | Chris | — | geprüft 14.12., archiviert (PR #96) |
| 0C.2 | Präsentation nach Feedback 16.11.; Probe mit Stoppuhr | Protokoll 16.11. | S | Chris | — | Folien erledigt (PR #86), Stoppuhr offen |
| 0T | Quick-Fixes (Top-Endkunden-Zeitraum, UID optional, „Lizenzgeber“) | Punkt 7, 10 | XS | Tobias | — | erledigt (PR #90) |
| 1C | Artikelstamm (BMD-Nr., PP, QP, Preiszonen AT/DE, MwSt je Land, Produktgruppe, Fachbereich, Snapshot) | Punkt 5; §5.1, §5.2 | L | Chris | — | erledigt (PR #89) |
| 1T | Bestätigung vor dem Absenden (3 Pflicht-Checkboxen, Protokolltabelle, Mails) | Punkt 6; §7.2.1 | M | Tobias | 0T | gemergt (PR #98, `order-confirmation-with-legal-consent`, A-07, A-08) |
| 2C.1 | Partner-Stammdaten (Anrede, Titel, Vor-/Nachname, Straße+Hausnummer in einem Feld) | Punkt 9 | M | Chris | 1C | erledigt (PR #91) |
| 2C.2 | **Nachweise durch die Firma hochladen und einem Partner zuordnen** (Erweiterung Gewerbenachweis-Modul) | Punkt 12 | S | Chris | 2C.1 | erledigt (PR #93, #94) |
| 2T | Kunden-Mindestdaten + Kundentyp Privat/Firma; schließt A-02 | §8.3, Punkt 16 | M | Tobias | 1T | 2T.a `add-customer-master-data` umgesetzt (15.12.2026, A-02 geschlossen, neu A-09); 2T.b `snapshot-order-addresses` umgesetzt (15.12.2026, Zone nach Lieferland, Snapshot an der Bestellung; A-04 ergänzt, neu A-10) |
| 3C.1 | Import-Musterdatei + Datenexport Partner und Artikel | Punkt 13 | S | Chris | 1C, 2C.1 | gemergt (PR #95, `add-import-template-and-export`); optionale Artikelmerkmale gemergt (#109) |
| 3C.2 | Datenexport Endkunden | Punkt 13 | XS | Chris | 3C.1, 2T | `add-customer-export` gemergt (#103), live geprüft (17.12.). Excel für bestätigte Portal-Endkunden, Suche und Filter über alle Seiten. |
| 3T | Endkunden-Übersicht für die Firma | Punkt 4 | M | Tobias | 2T | umgesetzt (15.12.2026, `company-endcustomer-overview`; A-11) |
| 4C | Datenmodell Schulung und Warenbesitz (Fachbereiche, Einschulungsberechtigung), nur Modell + Firmenpflege | §11, Modul B | L | Chris | 1C | `add-partner-training-model` Teil A (Schulungen) gemergt (PR #97). Doku-Aufgabe 3.2 erledigt (#102, A-12). B1 gemergt (#104). B2 gemergt (#106), CI grün (Pilot). Firmenfreigabe für Q1–Q3, Q5, Q7 und Q10 offen. |
| 4C.2 | Einschulungsvorgang (Zuteilung, Status, Nachweis, Kundenmail) | §11.4–11.6 | M–L | Chris | 4C, **4T.1**; *Firmenregeln* | Pilot (#107, #115), Change A lokal vollständig abgenommen am 22.12. (28/28 Fokus, 613/613 Gesamt). Change B (Firmenverwaltung) C (Durchführung, Nachweis) und D (Mails) lokal abgenommen und gemergt am 22.12. (#119); produktiver Auslöser und Bonusübergabe offen. |
| 4T.1 | Provision neu (PP-Basis, Karrierestufen, Bewegungen, „Vorläufige Werte“) | Punkt 8; §6, §10 | XL | Tobias | 1C; *Firmenregeln* | umgesetzt und archiviert (19.12.2026, PR #110), Annahmen K1–K6 bis zur Firmenantwort |
| 4T.2 | Eigenbestellung des Partners | Punkt 1; §10.2 | M | Tobias | 4T.1 | erledigt, abgenommen und archiviert 19.12.2026 (`partner-internal-order`) |
| 4T.3 | Partnerwebsite vereinfachen (Bild, Kontakt, Begrüßung; Freigabe durch Firma) | Punkt 14, 15 | L | Tobias | 3T | offen |
| 5T.1 | Fachbereich-Icons auf der Partnerseite | §11.2, §14 | S | Tobias | 4T.3, 4C | offen |
| 5T.2 | Bestellstatus erweitern, Storno → negative Provisionsbewegungen | §7.3 | M | Tobias | 4T.1 | offen |

Laufend: neue Abweichungen sofort in `Abweichungen_Pflichtenheft.md`; Checkliste „Vor echten Daten“ (Handoff);
`decouple-partner-number-from-login` wartet auf BMD-Beispieldaten.

Später: Gutscheine/Aktionen/Warenkorbgrenzen (§9), Bonusberechnung Einschulung (§11.4), Leihvorgänge (§12/13),
UID-Checkbox bei Selbstregistrierung (Punkt 11), Endkunde wird Partner (Punkt 17), BMD-Schnittstelle/Steuermatrix.

## 4C.2 – Reihenfolge A bis D

**A bis D sind seit 22.12.2026 gemergt (#119). Der gemeinsame Test 2.5 ist von Tobias abgenommen und gemergt (#121).**
Den produktiven Betrieb separat freigeben. Empfohlen ist die Aktivierung
erst mit verfügbarer Firmenverwaltung, damit kein Fall unbeachtet bleibt. Die Kennzeichnungen 4C B1 und B2 bezeichnen die bereits
umgesetzten Artikelmerkmale und die Besitzpflege. Die folgenden Buchstaben gehören zu 4C.2.
[OpenSpec-Aufgaben](../openspec/changes/add-customer-instruction-process/tasks.md) bleiben
die Quelle für den Fortschritt. [Firmenfragen](../Documentation/Fragen_an_die_Firma.md)
und [Prüffälle](../Documentation/Prueffaelle_Einschulung.md) vor jeder Teilfreigabe abgleichen.

| Paket | Umfang und Abnahmekriterium | Voraussetzung und Grenze |
|---|---|---|
| A · Bestellanbindung (M) | Lokaler Testanschluss fertig für Partnerportal, Firma und Shop. Zugelassene Einzelpositionen lösen einen Fall aus; berechtigter Verkäufer zuerst, sonst automatisch Ersatz nach offenen Zuteilungen. 28 gezielte und 613 Gesamtprüfungen erfolgreich. | Nur bestätigte Testartikel, DEV/TEST-Opt-in. Q8, P2, Nullrabatt, Setkennzeichen und produktive Herkunft bleiben mit Firma und Tobias abzustimmen. Keine rückwirkende Anlage. |
| B · Firmenverwaltung (M–L) | Übersicht, Filter, Zuteilung, Ersatz, erfolglose Suche und Korrektur gemeinsam umsetzen. Mandantengrenze, veraltete Eingaben und konkurrierende Aktionen prüfen. | Nach Abnahme von A auf #107 und #115 aufbauen. Testdaten isolieren. Vor Echtbetrieb P2 klären. Keine automatische Poolbuchung. |
| C · Durchführung (L) | Partneransicht, Annahme, Bestätigung und Nachweis gemeinsam absichern. Nach Neuzuteilung darf der frühere Partner weder lesen noch bestätigen. Ungültige Dateien und doppelte Bestätigung testen. | Zuteilungsvertrag aus B. P4 zu Identität und Nachweis klären. Eigenes Review wegen Rollenwechsel und Dateien. |
| D · Kundenmail (S–M) | Nach Bestätigung genau einen dauerhaften Versandauftrag erzeugen. Fehler mit Wiederholung prüfen, ohne die Bestätigung zu verlieren. | Bestätigungsereignis aus C. Bestehende Testumleitung beibehalten. Text und Empfänger abstimmen. Kundenantwort optional, Link separat. |

### Arbeitsplan für die nächste Sitzung ab 22.12.2026

**Nachtrag 22.12.2026:** B0 bis B3, C und D sind erledigt (OpenSpec-Aufgaben 6.1 bis 8.5). Die Zeilen zu B,
C und D beschreiben den Plan vor der Umsetzung. Weiter mit der gemeinsamen Abnahme mit 4T.1.

Die offene OpenSpec-Änderung `add-customer-instruction-process` steht nach A bei **12/21 Aufgaben**.
5.5 einschließlich 5.5.1–5.5.4 ist erledigt. 5.2 und 2.2 betreffen die spätere produktive
Auftragsanbindung und bleiben offen. Die folgenden Arbeitsschritte teilen die bestehenden Aufgaben
2.3, 2.4, 2.5, 3.1 und 3.2 für die weitere Planung auf; sie sind noch keine freigegebenen neuen
Implementierungsaufgaben. `tasks.md` bleibt der Fortschrittsnachweis.

| Schritt | Bereits vorhanden / zu erledigen | Reife und Abhängigkeit |
|---|---|---|
| B0 · Firmenverwaltung spezifizieren | Aktuellen Status- und Herkunftsvertrag, Seitenplatzierung, Listen-/Detailfelder, Filter, Aktionen, Testgrenze und API-DTOs festlegen. Empfehlungen im [Design](../openspec/changes/add-customer-instruction-process/design.md) prüfen und fehlende Entscheidungen Chris vorlegen. OpenSpec B-Tasks ergänzen; unabhängiger Planreview. | **Jetzt planungsbereit.** A ist lokal abgenommen. |
| B1 · Firmen-API | `replace`, `closeWithoutEligiblePerson`, `result`, `correctPilot` aus `CustomerInstructionService` wiederverwenden. Firmenbezogene Liste, Detailansicht, berechtigte Kandidaten und History ergänzen. Controller aus `CurrentCompany`/`CurrentActor`, IDs und Revision prüfen. | Interne Schreiblogik **implementierungsbereit zur Wiederverwendung**; neuer REST-/Lesevertrag erst nach B0. |
| B2 · Firmenoberfläche | Fallliste mit Status-, Fachbereichs- und Partnerfilter, Details, Zuteilen/Ersetzen, erfolgloser Abschluss mit Grund, Korrektur mit Grund, Verlauf und stabile Statusanzeige. Bestehende Komponenten/Nav/API-Muster; Tobias' Gestaltung respektieren. | Nach B0 und stabilen DTOs aus B1. |
| B3 · Abnahme B | Rollen-/Mandantentests, fremde Fälle/Partner, veraltete Revision, konkurrierende Aktionen, Verlust der Berechtigung, expliziter Abschluss/Korrektur; echte lokale Bestelltestfälle und Browser 1280/390 px. | Nach B1/B2. Vollständige Tests und Paketbuild, Review, OpenSpec und Handoff. |
| C0/C · Partnerablauf und Nachweis | Statusübergänge für Annahme/Termin/Durchführung, persönliche Identifikation P4, Onlineformular/Papierbeleg, Dateirechte und erlaubte Belege planen. Erst danach Partner-API, Portalansicht und Nachweisspeicherung umsetzen. | **Planung offen**, nach B. Lokaler Pilot mit Chris' ausdrücklichen Annahmen möglich; echte Identität/Nachweise brauchen Firmenfreigabe. |
| D0/D · Kundenmail | Auslöser erst nach gültiger Bestätigung, genau ein persistierter Versandauftrag, Wiederholung, Testumleitung und Sichtbarkeit von Fehlern. Text/Empfänger und optionale Kundenantwort klären; vorhandene Mail-/Outbox-Infrastruktur prüfen. | **Planung offen**, nach C. |
| Gemeinsame Abnahme mit 4T.1 | Testverbraucher und Korrektur mit Tobias, Wiederholung, Storno/Retoure, Zahlung und Pool sauber trennen. 5.2/2.2 und 1.1/1.2 anhand der Firmenantworten schließen; 2.5/3.2 abnehmen. | Testvertrag nach C/D, produktiver Bonus und Rückabwicklung warten auf P1/P3 und BP1–BP8. |

#### Modell- und Aufgabenverteilung für die nächsten Pakete

**Änderung durch Chris am 22.12.2026:** In Claude-Sitzungen übernimmt hauptsächlich Claude Opus 5.6
Planung, Backend, Frontend und Tests. Plan-, Diff- und Sicherheitsreviews laufen weiter unabhängig in
getrenntem Kontext. Die folgende Matrix gilt für Codex-Sitzungen.

Die gespeicherte Modellmatrix aus AGENTS.md gilt weiter. Modelle werden pro klar abgegrenztem
Auftrag eingesetzt und nur so weit parallelisiert, wie die Schreibbereiche getrennt sind.
Bei nicht verfügbarem Modell die kleinste geeignete Alternative dokumentieren; Review-Freigaben
bleiben offen, bis die entsprechende unabhängige Prüfung tatsächlich durchgeführt wurde.

| Rolle / Modell | Aufgabe und Ownership | Übergabe / Startbedingung |
|---|---|---|
| Orchestrator · GPT-6.2 Sol / Medium | Arbeitsstand prüfen, fachliche Fragen an Chris, Plan/DoD, Abhängigkeiten, Agenten koordinieren, tatsächliche Testergebnisse sammeln, Kontext und WorkAddict. | Start jeder Sitzung; nach jeder Frage auf alle Antworten warten, bevor abhängige Arbeit startet. |
| Planung · GPT-6.2 Sol / High | B0 in den vier Artefakten des aktiven OpenSpec-Changes; später C0/D0 nacheinander. Keine Java-/Frontend-Änderungen. | Entscheidungstabelle, APIs/DTOs, Zustände, Abnahmematrix und Tasks an Architekturreview. |
| Architektur-/Planreview · GPT-6.3 Astra / Low | Read-only: Firmen- und Partnergrenzen, Quellenkennzeichnung, Status-/Revisionsmodell, Datenschutz. | Vor Freigabe von B1/B2; Befunde anhängen. |
| Backend · GPT-6.1 Terra / High | B1: neue Firmen-Resource/DTOs und minimale Erweiterungen `backend/.../training/`, bestehende Berechtigungs-/Zuteilungslogik erhalten. Später C/D je freigegebenem Vertrag. | Nach Planreview; nur zugewiesene Produktionsdateien. |
| Frontend · GPT-6 Luna / High | B2: zuständige Firmen-Web-Component, bestehender API-Aufruf, Routing/Nav nach Quellprüfung. Funktionale Oberfläche im bestehenden PAPO-Design. Später eigene Partneransicht in C. | Nach DTO-Vertrag; Tobias übernimmt visuelle Gestaltungsabnahme. |
| Tests · GPT-6 Luna / High | `backend/src/test/java/.../training/` und ggf. passende bestehende Testhilfen, separate Schreibbereiche. REST- und Konkurrenztests auf realen Testdaten, vorhandene A-Tests erhalten. | Nach definiertem API-Vertrag; Maven-Läufe koordinieren. |
| Diff-/Security-Review · GPT-6.3 Astra / Low bzw. High | Generische Korrektheit plus Security bei Rollen, Mandanten, Nachweisen, Dateizugriff. Bei Schemaänderung zusätzlich Database-Review. | Nach gezielten Tests; nur relevanter Diff, Anforderungen und Belege. |
| Abnahme · Orchestrator | Deterministisch Maven, Paket, OpenSpec, Git-Diff, JS-Syntax und Browser 1280/390 px bei UI; Upgrade/Rollback bei neuer Schemaänderung. | Nach Fixes der Reviews; Häkchen erst nach tatsächlicher Prüfung. |

**Git-/Zeitgrenze:** A liegt auf `feat/instruction-order-source` uncommittet. B0 kann auf
diesem Arbeitsstand geplant werden. Vor B-Implementierung die Trennung der Arbeitspakete mit
Chris festlegen (A committen lassen oder ausdrücklich einen gemeinsamen Arbeitsstand freigeben).
Chris führt Git-Veröffentlichungen selbst aus. Stashes, bestehende fremde Dateien, Tobias'
Claude-Konfiguration und das uncommittete Prompt-Register erhalten. WorkAddict nur für aktive,
überlappungsfreie Projektzeit ergänzen; Wartezeiten auf Antworten/Freigaben und Parallelagentenzeit
nicht doppelt erfassen.

**Gemeinsamer Abschlusstest mit Tobias.** Verkauf, Ersatz, Bestätigung, erfolglose Suche,
doppelte Meldung, spätere Korrektur und Retoure mit einem Testverbraucher durchspielen.
4C.2 liefert Ergebnis und Korrektur. Tobias verantwortet Zahlung, einmalige Buchung,
Pool und Gegenbuchung. P1, P3 und die Poolfragen vor echten Buchungen klären.

**Arbeitsweise pro Paket.** Bestehenden Entwurf wiederverwenden. Vor Umsetzung die passenden
Anforderungen und Aufgaben einem eigenen Branch und prüfbaren Umfang zuordnen. Nur relevante
Quellen und Diffs an Agenten geben. Eine Person oder ein Agent je Schreibbereich. Erst gezielte
Tests, dann ein unabhängiges Review des Paketdiffs. Befunde beheben und den vollständigen
Backend-Build auf Testport 8091, OpenSpec und Whitespace prüfen. Bei UI zusätzlich 1280 und
390 px sowie JS-Syntax, bei Schemaänderung PostgreSQL-Upgrade und Rollback prüfen.
Nur freigegebene Pakete veröffentlichen und bei grünem CI mergen. Den übergeordneten Change
erst nach den offenen Integrationen und Abnahmen archivieren.

**Weitere Arbeit.** Für 4C B2 fehlen Firmenbeispiele, Belegarten und Wiederfreigabe
(4.3 und 4.5). Separat bleiben BMD-Beispieldaten, echte Mail-Empfänger, Thesis-Abnahme und
Präsentationsprobe offen. Tobias bearbeitet Shop, Bestellstatus und Provisionsmodell.

## Abstimmung 4C und 4T am 22.12.2026

Vorschlag für parallele Arbeit. Die Voraussetzungen in der Tabelle gelten für den vollständigen
Abschluss. Die [Fragenliste](../Documentation/Fragen_an_die_Firma.md) und die
[Annahmen in A-12](../Documentation/Abweichungen_Pflichtenheft.md) bilden die Gesprächsgrundlage.

| Wer | Was unabhängig vorbereitet werden kann | Was noch fehlt |
|---|---|---|
| Tobias · 4T.1 | Provisionsmodell gemergt (#110). Bonusübergabe und einmalige Buchung gemeinsam prüfen. | Firmenregeln und P1 für verbindliche Beträge. Für den tatsächlichen Bonus zusätzlich bestätigte Durchführung, Zahlungsdaten und P3. |
| Chris · 4C Teil B | Artikelmerkmale (#104) und Besitzpilot (#106) mit Firmenbeispielen abgleichen. Q4, Q6 und Q9 betreffen bereits umgesetzte Schulungen. | Firmenentscheidungen zu Besitz und Nachweis. Die Berechtigung nach §11.3 braucht keine Provisionsberechnung. |
| Chris · 4C.2 | Interner Pilot und lokaler Bestellanschluss A abgenommen. B-Firmenverwaltung planen, danach C/D. | Q8, P2, P4 und produktive Herkunft, tatsächliche Nachweise/Identität und Kundenmail; Nullrabatt/Produktivstart abstimmen. |
| Tobias · 4T.3 | Partnerwebsite unabhängig von der Provision bearbeiten. 3T ist gemergt. | Öffentliche Schulungssymbole folgen separat in 5T.1. |

**Gemeinsame Schnittstelle vor der Umsetzung abstimmen.** Der Auftrag liefert Firma, Position,
Verkäufer, Fachbereich, Einschulungspflicht, gegebenenfalls Setkomponente und angewendeten Eigenrabatt.
4C.2 liefert je Leistung die stabile Kennung, den Bezug zur Position, die bestätigende ausführende
Person, Bestätigungszeit und Nachweisstatus. 4T.1 verknüpft die Leistung mit der passenden Bewegung
und prüft doppelte Freigaben. Rückabwicklungen referenzieren die ursprüngliche Bewegung.

**Stand 20.12.2026.** #110 liefert Momentaufnahmen für Fachbereich und Einschulungspflicht.
#111 ergänzt Eigenbestellungen. 4C.2 liefert im Pilot ein Ergebnis je Firma und Leistung sowie
gegebenenfalls eine separate Korrektur. [Prüffälle und Abruf](../Documentation/Prueffaelle_Einschulung.md).
Der lokale Anschluss an tatsächliche Testbestellungen ist seit 22.12. abgenommen. Offen bleiben
die Freigabe und der Herkunftsvertrag für produktive Aufträge, Zahlungsprüfung und Bonusbuchung.
