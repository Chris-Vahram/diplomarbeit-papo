# Offene Fragen an die Firma

Stand 22.12.2026 · Für das Gespräch mit der Firma über die Betreuung.
Kurzfassung zum Ausfüllen beim Termin: [Fragebogen](Fuer_Kunden/Quellen/Firmentermin_Fragebogen.md).
Bitte Antwort, Datum und bestätigende Stelle festhalten. Vertrauliche Beispiele und Konditionen
bleiben außerhalb des öffentlichen Repositorys.

Die konkreten [Pilotentscheidungen von Chris und Übergabefragen an Tobias](Prueffaelle_Einschulung.md) stehen bei den Prüffällen. Die Antwortspalten unten sind für die Bestätigung durch die Firma vorgesehen.

## Zuerst klären

1. **Artikelbeispiele (Q1, Q8).** Bitte je einen Artikel mit und ohne Einschulung sowie ein Set nennen
   und für jedes Beispiel beide Merkmale getrennt angeben. Ein Artikel kann Besitz nachweisen, ohne
   selbst eine Einschulung auszulösen.
2. **Besitz (Q2, Q3, Q5, Q7, Q10).** Welchen Beleg prüft wer? Wann beginnt und endet die Berechtigung?
3. **Abrechnung (Q8 und P1–P4).** Bitte einen Verkauf mit anderer ausführender Person,
   einer Neuzuteilung und einer Teilretoure gemeinsam durchspielen.

## Schulungen und Warenbesitz

Die Nummern entsprechen dem [4C-Entwurf](../openspec/changes/add-partner-training-model/design.md).
Die vorläufigen Annahmen stehen in [A-12](Abweichungen_Pflichtenheft.md#a-12--schulungsstand-und-einschulungsberechtigung).

| Nr. | Frage | Antwort / Datum |
|---|---|---|
| Q1 | Welche konkreten Artikel markiert die Firma als „Besitz qualifiziert“? Gibt es weitere Bedingungen wie einen Mindestwert? | |
| Q2 | Was gilt als Besitznachweis, etwa eine Bestellung, eine Rechnung oder eine Seriennummer? | |
| Q3 | Was passiert mit bestehendem Warenbesitz, wenn der Artikel den Fachbereich wechselt oder die Qualifikation verliert? | |
| Q4 | Zählt eine Wiederholung vor genau 365 Tagen noch für das Krönchen? | |
| Q5 | Bleibt die Einschulungsberechtigung bei inaktivem Fachbereich bestehen? | |
| Q6 | Dürfen neben der Firma auch Trainer oder Partner Schulungen erfassen? | |
| Q7 | Sollen Eigenbestellungen oder Leihvorgänge automatisch als Warenbesitz gelten? | |
| Q8 | Welche Artikel und Setkomponenten erfordern eine Einschulung? Wie viele Leistungen entstehen bei mehreren Geräten, und wann wird der Vorgang eröffnet? | |
| Q9 | Welche Reihenfolge gilt für Grundschulung und Wiederholung, auch bei gleichem Datum und bei Korrekturen? | |
| Q10 | Steuern Beginn und Ende den Besitzstatus automatisch oder dokumentieren sie ihn nur? | |

## Provision und Übergabe zwischen 4C.2 und 4T.1

| Nr. | Frage | Antwort / Datum |
|---|---|---|
| P1 | Welche Version der Karrierestufe und welche Produktregel gelten, wenn Verkauf, Durchführung und Zahlung in verschiedene Monate fallen? Wie werden PP in Geld umgerechnet und gerundet? | |
| P2 | Wer wählt einen Ersatz, wenn der Verkäufer nicht berechtigt ist? Nach welchen Kriterien erfolgt eine automatische Zuteilung, falls sie erwünscht ist? Wann wird die Berechtigung erneut geprüft und was gilt, wenn bis zur Bestätigung niemand mehr berechtigt ist? | |
| P3 | Was passiert bei einer Bestätigung nach dem Abrechnungslauf, einer Teilretoure oder einem Storno nach Durchführung? Wie wird die Korrektur auf beide Anteile verteilt? | |
| P4 | Reicht die Bestätigung über das gemeinsame Partnerkonto oder muss die ausführende Person einzeln identifiziert werden? Welcher Nachweis genügt? | |

**Bereits vorgegeben** (§§10–11, BR-12–16 und BR-28–30). Grundschulung, aktiver Partner und
aktiver qualifizierender Besitz im selben Fachbereich sind erforderlich. Das Krönchen ist rein informativ.
Der berechtigte Verkäufer erhält die Zuteilung, sonst eine andere berechtigte Person. Die ausführende
Person bestätigt die Durchführung. Die Gegenbestätigung des Kunden ist optional. Der Bonus darf je
Leistung nur einmal endgültig berücksichtigt werden. Der reguläre Abrechnungslauf richtet sich nach
dem Zahlungseingang und erfolgt am 20. des Folgemonats. Der im Pflichtenheft genannte Geräteeigenkauf
mit angewendetem Eigenrabatt löst weder provisionsrelevante Einschulung noch Bonus aus.

## Karrierestufen und vorläufige Werte

Annahmen bis zur Antwort in [A-14](Abweichungen_Pflichtenheft.md#a-14--karrierestufen-und-vorläufige-werte-regeln-fehlen),
Umsetzung in `add-career-levels-and-commission-ledger` (4T.1).

| Nr. | Frage | Antwort / Datum |
|---|---|---|
| K1 | Über welchen Zeitraum werden QP für die Stufe gezählt: seit Beginn, je Monat oder Jahr, oder rollierend? | |
| K2 | Kann ein Partner wieder absteigen? Wenn ja, automatisch oder nur durch die Firma? | |
| K3 | Zählen vorläufige QP schon für den Aufstieg oder erst bezahlte oder abgerechnete? | |
| K4 | Ab wann gilt der Satz einer neuen Stufe: sofort, für neue Bestellungen oder ab dem nächsten Abrechnungszeitraum? (siehe auch P1) | |
| K5 | Mit welcher Stufe und welchen QP starten bestehende Partner? | |
| K6 | Welcher Satz gilt für Artikel ohne Provisionsmodell („KEINES“), die trotzdem PP haben? | |
| K7 | Wer erfasst das Bezahldatum, solange es keine Anbindung an die Buchhaltung gibt? | |

## Bonuspool

Geplante Umsetzung in [A-13](Abweichungen_Pflichtenheft.md#a-13--bonuspool-qualifikation-und-zuführung).

| Nr. | Frage | Antwort / Datum |
|---|---|---|
| BP1 | Was ist mit „Partnerqualifikation“ in §10.5 gemeint: Einschulungsberechtigung, Karrierestufe oder etwas anderes? | |
| BP2 | Welche Boni können in den Pool fließen: nur der Einschulungsbonus oder weitere? | |
| BP3 | Reicht es, wenn die Firma den Vorgang auf „Keine berechtigte Person“ setzt? Gibt es dafür eine Frist? | |
| BP4 | Welcher Zeitpunkt zählt für die Berechtigung: Bestellung, Zuteilung, Durchführung oder Bezahlung? | |
| BP5 | Kann ein Betrag aus dem Pool zurückgebucht werden, wenn später doch eine berechtigte Person die Einschulung durchführt? | |
| BP6 | Fließt bei einem Eigeneinkauf mit Eigenrabatt (§10.2) nichts in den Pool, weil der Bonus dort gar nicht entsteht? | |
| BP7 | Wer verwendet Geld aus dem Pool, wofür, und darf der Stand durch Stornos negativ werden? | |
| BP8 | Welcher Bonussatz gilt für den Pool, wenn es keine berechtigte Person gibt: der der Stufe des Verkäufers, ein fester Satz oder ein anderer? | |

## Eigenbestellung

Annahmen bis zur Antwort in [A-15](Abweichungen_Pflichtenheft.md#a-15--eigenbestellung-abgeschlossen-statt-bezahlt-und-weitere-annahmen),
Umsetzung in `partner-internal-order` (4T.2).

| Nr. | Frage | Antwort / Datum |
|---|---|---|
| E1 | Zählen die QP aus Eigenbestellungen für die Karrierestufe? | |
| E2 | Bringt eine Eigenbestellung ohne Rabatt (Gerät unter der Schwelle) eine Provision? | |
| E3 | Wird der Eigenrabatt vom Netto- oder vom Bruttopreis abgezogen, und wie wird gerundet? | |
| E4 | Gilt die Schwelle von 15.000 PP über die gesamte Partnerschaft oder je Abrechnungsjahr? | |
| E5 | Wird die Bestellung, mit der die Schwelle erreicht wird, schon rabattiert? | |

## Weitere Fragen aus dem Aufgabenplan

| Thema | Bitte an die Firma | Antwort / Datum |
|---|---|---|
| Nachweise (A-06) | Welche Dokumentarten müssen gleichzeitig vorliegen? Gilt ein Firmen-Upload sofort als akzeptiert? | |
| BMD | Bitte anonymisierte Partner- und Artikeldaten mit Nummernformaten, führenden Nullen und Feldbeschreibungen bereitstellen. | |
| Weitere Abweichungen | Offene Punkte zu Preiszonen, Steueridentifikation, Bestellbestätigung und Endkundenverwaltung stehen bei [A-04 bis A-11](Abweichungen_Pflichtenheft.md). | |
