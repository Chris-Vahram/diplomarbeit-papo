# PAPO – Aufgabenplan nach Firmen-Rückmeldung

**Stand:** 18.12.2026 (Plan vom 03.12.2026, Status ergänzt). Grundlage: Pflichtenheft der Firma V1.2
(07.08.2026), Test- und Änderungsliste (03.11.2026, Punkte 1–17), [FIRMENFEEDBACK_2026-11-03.md](FIRMENFEEDBACK_2026-11-03.md),
Besprechungsprotokolle 12.10. und 16.11., [Abweichungen_Pflichtenheft.md](../Documentation/Abweichungen_Pflichtenheft.md).
Originale der Firma nur lokal in `private/` (Repo ist öffentlich).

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
| 3C.1 | Import-Musterdatei + Datenexport Partner und Artikel | Punkt 13 | S | Chris | 1C, 2C.1 | gemergt (PR #95, `add-import-template-and-export`); optionale Artikelmerkmale für Excel/CSV lokal ergänzt |
| 3C.2 | Datenexport Endkunden | Punkt 13 | XS | Chris | 3C.1, 2T | `add-customer-export` gemergt (#103), live geprüft (17.12.). Excel für bestätigte Portal-Endkunden, Suche und Filter über alle Seiten. |
| 3T | Endkunden-Übersicht für die Firma | Punkt 4 | M | Tobias | 2T | umgesetzt (15.12.2026, `company-endcustomer-overview`; A-11) |
| 4C | Datenmodell Schulung und Warenbesitz (Fachbereiche, Einschulungsberechtigung), nur Modell + Firmenpflege | §11, Modul B | L | Chris | 1C | `add-partner-training-model` Teil A (Schulungen) gemergt (PR #97). Doku-Aufgabe 3.2 erledigt (#102, A-12). B1 gemergt (#104). B2 gemergt (#106), CI grün (Pilot). Firmenfreigabe für Q1–Q3, Q5, Q7 und Q10 offen. |
| 4C.2 | Einschulungsvorgang (Zuteilung, Status, Nachweis, Kundenmail) | §11.4–11.6 | M–L | Chris | 4C, **4T.1**; *Firmenregeln* | interner Pilot gemergt (#107); echte Auftragsanbindung offen (aus 4C herausgelöst) |
| 4T.1 | Provision neu (PP-Basis, Karrierestufen, Bewegungen, „Vorläufige Werte“) | Punkt 8; §6, §10 | XL | Tobias | 1C; *Firmenregeln* | umgesetzt und archiviert (19.12.2026, PR #110), Annahmen K1–K6 bis zur Firmenantwort |
| 4T.2 | Eigenbestellung des Partners | Punkt 1; §10.2 | M | Tobias | 4T.1 | erledigt, abgenommen und archiviert 19.12.2026 (`partner-internal-order`) |
| 4T.3 | Partnerwebsite vereinfachen (Bild, Kontakt, Begrüßung; Freigabe durch Firma) | Punkt 14, 15 | L | Tobias | 3T | offen |
| 5T.1 | Fachbereich-Icons auf der Partnerseite | §11.2, §14 | S | Tobias | 4T.3, 4C | offen |
| 5T.2 | Bestellstatus erweitern, Storno → negative Provisionsbewegungen | §7.3 | M | Tobias | 4T.1 | offen |

Laufend: neue Abweichungen sofort in `Abweichungen_Pflichtenheft.md`; Checkliste „Vor echten Daten“ (Handoff);
`decouple-partner-number-from-login` wartet auf BMD-Beispieldaten.

Später: Gutscheine/Aktionen/Warenkorbgrenzen (§9), Bonusberechnung Einschulung (§11.4), Leihvorgänge (§12/13),
UID-Checkbox bei Selbstregistrierung (Punkt 11), Endkunde wird Partner (Punkt 17), BMD-Schnittstelle/Steuermatrix.

## Nächste Änderungen für Chris

1. **4C B1 – Artikelmerkmale** gemergt und live (#104). [Aufgaben 1.1, 2.1 und 4.1–4.2](../openspec/changes/add-partner-training-model/tasks.md). Beide Felder unabhängig pflegen, Altartikel offen lassen. Kein automatischer Vorgang.
2. **Parallel mit Tobias** ein Beispiel für Verkauf, Neuzuteilung und Retoure bis zur Übergabe durchspielen. [4C.2, Aufgabe 1.1](../openspec/changes/add-customer-instruction-process/tasks.md). Vereinbaren, wer die Auftragsdaten liefert.
3. **4C B2 – Warenbesitz und Berechtigung** nach Klärung der relevanten Firmenfragen auf `feat/partner-ownership`. Danach den bestehenden 4C-Change abschließen.
4. **4C.2 – Einschulung** als [eigener Entwurf](../openspec/changes/add-customer-instruction-process/design.md) auf `feat/customer-instruction-process`. Nach den Entscheidungen zunächst mit Testfällen und anschließend mit echten Auftragsdaten verbinden. Geldbewegungen bleiben separat.

## Abstimmung 4C und 4T am 17.12.2026

Vorschlag für parallele Arbeit. Die Voraussetzungen in der Tabelle gelten für den vollständigen
Abschluss. Die [Fragenliste](../Documentation/Fragen_an_die_Firma.md) und die
[Annahmen in A-12](../Documentation/Abweichungen_Pflichtenheft.md) bilden die Gesprächsgrundlage.

| Wer | Was unabhängig vorbereitet werden kann | Was noch fehlt |
|---|---|---|
| Tobias · 4T.1 | PP/QP aus Bestellpositionen anzeigen, vorläufige Werte kennzeichnen, versionierte Regeln und positive/negative Bewegungen planen. Verkaufsanteil und Bonus separat abbilden. | Firmenregeln und P1 für verbindliche Beträge. Für den tatsächlichen Bonus zusätzlich bestätigte Durchführung, Zahlungsdaten und P3. |
| Chris · 4C Teil B | Zwei getrennte Artikelmerkmale und Testfälle für die Berechtigung spezifizieren. Q4, Q6 und Q9 betreffen bereits umgesetzte Schulungen. | Firmenentscheidungen zu Besitz und Nachweis. Die Berechtigung nach §11.3 braucht keine Provisionsberechnung. |
| Chris · 4C.2 | Statusfolge nach §11.5, Neuzuteilung, Bestätigung und Nachweis mit Beispieldaten planen. | Artikelmerkmale und Fachbereich zum Bestellzeitpunkt, Berechtigung aus 4C, Q8 und P2. Den Ausschluss beim rabattierten Geräteeigenkauf mit 4T.2 abstimmen. |
| Tobias · 4T.3 | Partnerwebsite unabhängig von der Provision bearbeiten. 3T ist gemergt. | Öffentliche Schulungssymbole folgen separat in 5T.1. |

**Gemeinsame Schnittstelle vor der Umsetzung abstimmen.** Der Auftrag liefert Firma, Position,
Verkäufer, Fachbereich, Einschulungspflicht, gegebenenfalls Setkomponente und angewendeten Eigenrabatt.
4C.2 liefert je Leistung die stabile Kennung, den Bezug zur Position, die bestätigende ausführende
Person, Bestätigungszeit und Nachweisstatus. 4T.1 verknüpft die Leistung mit der passenden Bewegung
und prüft doppelte Freigaben. Rückabwicklungen referenzieren die ursprüngliche Bewegung.

**Stand im Code bei db21be9.** OrderItem speichert PP, QP und Produktgruppe. Fachbereich und
Einschulungspflicht fehlen als Momentaufnahme. CommissionRecord ordnet einer Bestellung genau
einen Datensatz zu. CommissionService berechnet ihn aus Nettowert und Partnerprozentsatz.
Ein zweiter Empfänger erfordert getrennte Bewegungen. Die bestehende Zuordnung einfach zu überschreiben
würde den Verkaufsanteil verfälschen. Die Bonusberechnung bleibt eine spätere eigene Aufgabe.
