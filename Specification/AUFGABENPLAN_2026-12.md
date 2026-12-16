# PAPO – Aufgabenplan nach Firmen-Rückmeldung

**Stand:** 16.12.2026 (Plan vom 03.12.2026, Status ergänzt). Grundlage: Pflichtenheft der Firma V1.2
(07.08.2026), Test- und Änderungsliste (03.11.2026, Punkte 1–17), [FIRMENFEEDBACK_2026-11-03.md](FIRMENFEEDBACK_2026-11-03.md),
Besprechungsprotokolle 12.10. und 16.11., [Abweichungen_Pflichtenheft.md](../Documentation/Abweichungen_Pflichtenheft.md).
Originale der Firma nur lokal in `private/` (Repo ist öffentlich).

Erledigt: DOI mit Ermächtigung (Punkt 3), durchsichtiger Dialog (Punkt 2), 0C.1, 0C.2 (Folien; Stoppuhr-Probe offen),
0T (Quick-Fixes, PR #90), 1C (`extend-article-master`, PR #89), 2C.1 (`extend-partner-master-data`, PR #91),
2C.2, 3C.1 und 1T. Bei 4C ist Teil A gemergt. 2T und 3T sind auf origin/main gemergt.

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
| 3C.1 | Import-Musterdatei + Datenexport Partner und Artikel | Punkt 13 | S | Chris | 1C, 2C.1 | gemergt (PR #95, `add-import-template-and-export`) |
| 3C.2 | Datenexport Endkunden | Punkt 13 | XS | Chris | 3C.1, 2T | `add-customer-export` lokal umgesetzt und geprüft (16.12.). Excel für bestätigte Portal-Endkunden, Suche und Filter über alle Seiten. |
| 3T | Endkunden-Übersicht für die Firma | Punkt 4 | M | Tobias | 2T | umgesetzt (15.12.2026, `company-endcustomer-overview`; A-11) |
| 4C | Datenmodell Schulung und Warenbesitz (Fachbereiche, Einschulungsberechtigung), nur Modell + Firmenpflege | §11, Modul B | L | Chris | 1C | `add-partner-training-model` Teil A (Schulungen) gemergt (PR #97). Doku-Aufgabe 3.2 lokal erledigt (A-12). Teil B (Warenbesitz und Berechtigung) wartet auf Firmenantworten Q1–Q10. |
| 4C.2 | Einschulungsvorgang (Zuteilung, Status, Nachweis, Kundenmail) | §11.4–11.6 | M–L | Chris | 4C, **4T.1**; *Firmenregeln* | offen (aus 4C herausgelöst) |
| 4T.1 | Provision neu (PP-Basis, Karrierestufen, Bewegungen, „Vorläufige Werte“) | Punkt 8; §6, §10 | XL | Tobias | 1C; *Firmenregeln* | offen |
| 4T.2 | Eigenbestellung des Partners | Punkt 1; §10.2 | M | Tobias | 4T.1 | offen |
| 4T.3 | Partnerwebsite vereinfachen (Bild, Kontakt, Begrüßung; Freigabe durch Firma) | Punkt 14, 15 | L | Tobias | 3T | offen |
| 5T.1 | Fachbereich-Icons auf der Partnerseite | §11.2, §14 | S | Tobias | 4T.3, 4C | offen |
| 5T.2 | Bestellstatus erweitern, Storno → negative Provisionsbewegungen | §7.3 | M | Tobias | 4T.1 | offen |

Laufend: neue Abweichungen sofort in `Abweichungen_Pflichtenheft.md`; Checkliste „Vor echten Daten“ (Handoff);
`decouple-partner-number-from-login` wartet auf BMD-Beispieldaten.

Später: Gutscheine/Aktionen/Warenkorbgrenzen (§9), Bonusberechnung Einschulung (§11.4), Leihvorgänge (§12/13),
UID-Checkbox bei Selbstregistrierung (Punkt 11), Endkunde wird Partner (Punkt 17), BMD-Schnittstelle/Steuermatrix.
