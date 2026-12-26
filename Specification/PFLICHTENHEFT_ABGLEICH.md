# Abgleich mit den Pflichtenheften

**Stand:** 22.12.2026, gespeichert am 26.12.2026. Verglichen wurden das eigene Pflichtenheft
([FSD](functional_specification_document_partnerportal_final.md), FR-01 bis FR-25) und das Pflichtenheft der Firma
V1.2 vom 07.08.2026 (nur lokal in `private/`) mit Code und Doku. Die Testfälle der Firma wurden dabei **nicht einzeln
durchgespielt**. Entschiedene Abweichungen stehen in [Abweichungen_Pflichtenheft.md](../Documentation/Abweichungen_Pflichtenheft.md).

## Ergebnis

**Vom Diplomarbeitsumfang her ist die App fertig.** FR-01 bis FR-25 sind umgesetzt, FR-17 und FR-19 inzwischen
weitergehend als beschrieben (echter Mailversand, Provision nach PP und Karrierestufe). Offen ist nur der Import mit
echten Firmendaten. Das [Protokoll vom 22.12.2026](../Documentation/Besprechungsprotokolle/Besprechungsprotokoll_22_12_2026.txt)
bestätigt: mit etwas Polishing grundsätzlich fertig, alles Weitere ist firmenspezifische Anpassung. PAPO soll universell
bleiben und sich nicht zu sehr auf eine Firma ausrichten.

## Abnahmetestfälle der Firma (§17)

| Stand | Anzahl | Testfälle |
|---|---|---|
| Erfüllt | 7 | T-01 bis T-04, T-17, T-18, T-25 |
| Teilweise | 8 | T-05 bis T-10, T-19, T-22 |
| Fehlt | 3 | T-11, T-20, T-21 |
| Laut Firma erst später (Leihe) | 7 | T-12 bis T-16, T-23, T-24 |

T-03 ist mit der entschiedenen Abweichung A-01 erfüllt (Name und E-Mail bleiben bis zum Ende der Erinnerungsfrist).

## Was gegenüber dem Pflichtenheft der Firma fehlt

**1. Von der Firma mit „JETZT“ markiert (Modul A)**

- **Gutscheine und Aktionen (§9) fehlen ganz.** Größte Lücke gegenüber der Firma: Sie zählt beides zum „aktuellen
  Uni-Umfang“. Im Aufgabenplan steht es unter „Später“, im Fragebogen für die Firma fehlt es noch.
- Höchstmenge je Artikel oder Kategorie und Versandkostengrenze fehlen. Es gilt nur eine feste Obergrenze von 10.000 Stück.

**2. „Datenmodell jetzt“ (Modul B), teilweise umgesetzt**

- **Einschulung:** Ablauf fertig, aber nur in DEV/TEST. Der Bonus wird nicht gebucht.
- **Abrechnung:** Bezahldatum und Monatsabrechnung fehlen, alle Beträge bleiben „vorläufig“.
- **Bestellstatus:** drei Status. Entwurf, Storno, Retoure und „abgerechnet“ fehlen; Rückgaben bucht die Firma von Hand.
- **Partnerseite:** Fachbereich-Icons mit Krönchen fehlen. Der Partner sieht seinen Schulungsstand auch im Portal nicht.
- **Kleineres:** Regeln mit Gültig-ab-Datum, Sponsor-Struktur, Protokoll abgewiesener Zugriffe, Seriennummern, zeitlich
  befristete Artikel.

**3. Laut Firma später (Module C und D):** Leihe, Artikelsets, Mahnwesen, Steuermatrix, Lager, BMD-Schnittstelle.

## Was für die Diplomarbeit noch zählt

1. **Technische Doku und Anforderungsmatrix aktualisieren.** `docs/TECHNICAL_DOCUMENTATION.md` und
   `docs/REQUIREMENTS_TRACEABILITY.md` sind vom 25.09.2026 und in Teilen falsch: Dort sind E-Mails nur simuliert und
   Karrierestufen nicht vorhanden.
2. **UI-Doku:** Tobias prüft Text und Screenshots (`complete-thesis-documentation` 2.2), danach gemeinsamer Abgleich (3.1).
3. **Umfang:** Laut Protokoll vom 22.12. grundsätzlich fertig. Eine schriftliche Bestätigung, dass Gutscheine und Aktionen
   nicht zur Diplomarbeit gehören, fehlt; das Thema gehört in Abweichungsliste und Fragebogen.
4. **Präsentation** mit Stoppuhr proben und nach dem Protokoll vom 22.12. umstellen.
5. **Schriftliche Arbeit:** Ein Text ist im Repo nicht zu finden. Klären, ob er woanders liegt.

**Empfehlung:** keine großen neuen Funktionen beginnen, bevor Doku und Umfang geklärt sind.
