# Prüffälle für 4C B2 und 4C.2

Alle Beispiele sind synthetisch. Sie dienen der Abstimmung zwischen Chris und Tobias.
Offene Erwartungen erst nach einer Entscheidung als Anwendungstests übernehmen.

## Wer wartet auf wen? Stand 22.12.2026

| Arbeit | Stand | Wer die nächste Voraussetzung liefert |
|---|---|---|
| 4C Teil A · Schulungen | Gemergt in #97 | Firma bestätigt später Q4, Q6 und Q9 |
| 4C B1 · Zwei Artikelmerkmale | Implementiert und live (#104), CI und Deploy grün | Erledigt |
| 4C B2 · Besitz und Berechtigung | Pilot gemergt (#106) | Firma bestätigt Beispiele, Belegarten und Wiederfreigabe. |
| 4C.2 · Einschulung | Pilot (#107, #115) und lokal abgenommener Bestellanschluss A (22.12., 28 gezielte und 613 Gesamtprüfungen) | Chris kann B planen. Firma entscheidet Q8, P2 und P4. Tobias und Chris klären den produktiven Auftragsweg. |
| 4T.1 · Verkaufsprovision | Gemergt (#110) | Verbindliche Beträge brauchen Firmenregeln, insbesondere P1. |
| 4T.1 · Einschulungsbonus | Integration offen | Chris liefert die bestätigte Leistung und den ausführenden Partner. Tobias liefert Zahlungs- und Korrekturlogik. Firma klärt P1/P3. |
| 4T.2 · Eigenbestellung | Gemergt (#111) | Der angewendete Eigenrabatt steht in OrderItem.ownDiscountPercent. Nullrabatt bleibt für die Einschulung ungeklärt. |
| 4T.3 und 5T | Im Aufgabenplan | 4T.3 kann auf Basis von 3T starten. 5T.1 braucht die Partnerseite und den relevanten 4C-Stand. 5T.2 braucht Provisionsbewegungen für Storno und Retouren. |

Tobias blockiert die Besitzpflege B2 nicht. Chris blockiert das Bewegungsmodell und die
Verkaufsprovision nicht. Gegenseitig abhängig sind der Bestelleinstieg von 4C.2 und der
produktive Bonus. Der vollständige 4T.1-Merge ist für Tests von Zuteilung und Bestätigung
mit synthetischen Aufträgen entbehrlich.

## Pilotentscheidungen von Chris am 18.12.2026

Diese Auswahl gilt für die Vorbereitung des Piloten. Die Firmenfreigabe und die technische
Abstimmung mit Tobias sind separat offen.

| Bezug | Auswahl für den Pilot | Offen vor Echtbetrieb |
|---|---|---|
| Q2 | Firma prüft Besitz manuell und speichert eine Belegreferenz. | Firma bestätigt akzeptierte Belege. |
| Q3/Q5 | Historie behalten und neue Zuteilung auf Basis des betroffenen Besitzes bis zur Prüfung sperren. | Firma bestätigt Regel und Verfahren zur Wiederfreigabe. |
| Q7/Q10 | Beginn und Ende manuell erfassen. Keine automatische Übernahme aus Bestellung oder Leihe. | Firma bestätigt den manuellen Ablauf. |
| Q8 | 4C.2 mit Testaufträgen für Einzelartikel mit Menge eins vorbereiten. | Firma klärt Mengen, Sets und Auslöser. Tobias bestätigt die Auftragsdaten. |
| P2/P4 | Firma teilt Ersatz zu. Persönliche Bestätigung vor Echtbetrieb klären. | Firma entscheidet über Identitätsnachweis und Berechtigung zum Bestätigungszeitpunkt. |
| Q4 | Genau 365 Tage gelten weiterhin als aktuell. | Firma kann die bereits umgesetzte Regel bestätigen. |
| Q6/Q9 | Firma erfasst die Schulung. Grundschulung spätestens am Tag der Wiederholung. | Firma kann die bereits umgesetzten Regeln bestätigen. |
| P1/P3 | Zahlung, verspätete Bestätigung und Retoure mit Testfällen vorbereiten. Echte Bonusbuchung bleibt offen. | Firma und Tobias klären Berechnung, Fälligkeit, Korrekturen und technische Übergabe. |

Q1 bleibt bei der Firma. Für den Pilot reichen synthetische, ausdrücklich eingestufte Artikel.
Bei echten Artikeln braucht es bestätigte Zuordnungen. Die Firmenfragen bleiben in der
[Fragenliste](Fragen_an_die_Firma.md).

## Ergänzende Pilotentscheidungen von Chris am 22.12.2026

Für den lokalen Anschluss von Change A an den Bestellablauf gelten folgende Entscheidungen:

| Bezug | Auswahl für den lokalen Bestelltest |
|---|---|
| Q8 | Bei Bestellerstellung im Partnerportal, bei manueller Firmenbestellung und im Shop. Nur ausdrücklich bestätigte Test-Einzelartikel mit Menge eins. Keine nachträgliche Anlage für Altaufträge. |
| Eigenrabatt | Ein positiver Eigenrabatt schließt den Fall aus. Bei Nullrabatt oder fehlender Rabattangabe eines Eigenauftrags bleibt die Entscheidung offen. |
| P2 | Berechtigter Verkäufer zuerst. Sonst wählt das System einen berechtigten Ersatzpartner derselben Firma und desselben Fachbereichs mit den wenigsten offenen Zuteilungen aus dem lokalen Bestelltest. Bei Gleichstand entscheidet die niedrigste Partner-ID. Die Firma kann den Ersatz ändern. |
| Berechtigungsverlust | Bei Zuteilung, Ersatz und Bestätigung wird die Berechtigung geprüft. Ohne geeigneten Partner bleibt der Fall offen und muss durch die Firma bearbeitet werden. |
| Bestellcode | Chris erlaubt die lokale, minimale Anbindung an den von Tobias vorgeschlagenen Bestellauslöser. |

Die älteren synthetischen und ausdrücklich angelegten Testpositionen behalten ihre bisherige
Zuteilungsregel. Ein konkretes Testbeispiel mit zwei gleichermaßen berechtigten Ersatzpartnern:
A hat einen offenen lokalen Bestellfall, B hat keinen. Der nächste Fall eines unberechtigten
Verkäufers wird B zugeteilt. Beim folgenden Gleichstand entscheidet die Partner-ID. Eine
Wiederholung derselben Bestellpositionsmeldung ändert die Zuteilung nicht, auch nach manuellem Ersatz.
Die Firmenfragen zu Q8, P2, P4 und den späteren Bonusregeln bleiben für den Echtbetrieb offen.

## Prüffälle für die Firmenverwaltung B

**Stand 22.12.2026:** Lokal umgesetzt und geprüft. Chris hat entschieden: nur Fälle aus lokalen
Testbestellungen in DEV/TEST, Kundenname und volle Lieferadresse im Falldetail, Grund beim Zuteilen optional.

Die Fallanlage aus echten lokalen Testbestellungen ist technisch abgenommen. Für B sollen
die folgenden Szenarien bei der Spezifikationsfreigabe in die konkrete API-/Browser-Abnahme
übernommen werden (siehe [B-Planungsentwurf](../openspec/changes/add-customer-instruction-process/design.md#b--firmenverwaltung-planungsübergabe-22122026)).

- Berechtigter Verkäufer erscheint als automatisch zugeteilter Partner. Ein unberechtigter Verkäufer
  hat entweder den automatisch gewählten Ersatzpartner oder einen Fall zur Zuteilung.
- Die Firma ersetzt die Zuteilung durch einen aktuell berechtigten Partner. Bei einem konkurrierenden
  zweiten Antrag mit der alten Revision bleibt die erste Zuteilung erhalten. Der Verlauf zeigt beide
  tatsächlichen Bearbeitungsschritte. Belastbare Auswahlkriterien sind der bestehenden P2-Pilotregel
  entnommen; die Firma bestätigt sie vor Echtbetrieb.
- Die Firma versucht zu schließen, obwohl noch ein berechtigter Kandidat existiert. Die Aktion
  scheitert. Erst ohne berechtigte Person ist der ausdrücklich begründete Abschluss möglich.
- Eine abgeschlossene oder synthetisch bestätigte Testleistung wird einmal korrigiert. Das Original
  bleibt sichtbar, der Vorgang darf nicht erneut als Freigabe verarbeitet werden.
- Firma Zwei kann weder Auftragsdetails, Fälle, Verlauf noch Kandidaten von Firma Eins abrufen oder
  ändern. Gleich nummerierte synthetische Testfälle dürfen keine echten Bestelldetails anzeigen.
- Die lokale Firmenoberfläche wird bei Desktop- und Mobilgröße sowie Fehler, Reload, Konflikt und
  Doppelklick geprüft. Die genauen Anzeige- und Aktionsfelder sind Teil von B0.

P4, tatsächlicher Nachweis und Kundenbenachrichtigung werden erst in C/D spezifiziert. Q8, P2
und die produktive Herkunft bleiben für die Firmenfreigabe offen.

## Fragen direkt an Tobias

1. Ab welchem Ereignis und für welche Bestellwege liest 4C.2 die gespeicherte Position produktiv? Wie trennen wir produktive Leistungskennungen von den drei Testquellen? Der lokale Anschluss bei Bestellerstellung ist seit 22.12. geprüft.
2. Kann 4T.1 eine bestätigte Leistung aus einem Testdatensatz verarbeiten? Als Schlüssel schlage ich Firma und stabile Leistungskennung vor. Als Inhalt Auftragsposition, ausführender Partner, Bestätigungszeit und Nachweisstatus. P4 kann eine zusätzliche Referenz erforderlich machen.
3. Woher kommen Teilretoure und Storno? Wer prüft den fachlichen Ausschluss und wer verknüpft die Korrektur mit der ursprünglichen Bewegung?

| Antwort | Datum / Verantwortlich |
|---|---|
| Bestelldaten und Ereignis: Die Bestellposition speichert Provisionsmodell, Fachbereich und „Einschulung erforderlich“ (ja/nein/offen) beim Anlegen der Bestellung in `OrderService.createOrder`; 4C.2 liest die gespeicherte Position. Dazu ein Endstatus „Keine berechtigte Person“ mit Grund. Altpositionen bleiben leer. Change `add-career-levels-and-commission-ledger` (D12, D13). | 19.12.2026 · Tobias (Vorschlag, mit Chris abzustimmen) |
| Bestätigung und Deduplizierung: Die Provision holt Ergebnisse und Korrekturen selbst ab und speichert Firma, Leistungskennung und Art eindeutig in derselben Transaktion. Das kommt mit der Bonusbuchung. Die Übergabe soll zusätzlich das Durchführungsdatum liefern. Bei neuer Zuteilung nach einer Korrektur wäre eine laufende Nummer nötig. | 22.12.2026 · Tobias |
| Eigenrabatt und Rückabwicklung | |

## Sonstige offene Arbeit

- Der Paralleltest für den Nachweis ist mit #108 gemergt. Die offene Nachweisfrage A-06 bleibt separat.
- Thesis-Change wartet auf Tobis Prüfung von Text und Screenshots und den gemeinsamen Abgleich der Nachweise.
- BMD-Partnernummern warten auf anonymisierte Beispieldaten oder verbindliche Formatregeln sowie Bestätigung der OIDC-Zuordnung.
- Order-Mail-Change wartet auf den abschließenden Empfänger- und Zustellnachweis. Den alten Checklistenpunkt mit dem bereits dokumentierten SMTP-Betrieb abgleichen.
- Vor echten Daten die Betriebscheckliste abarbeiten. Präsentation mit Stoppuhr proben.
- Nachweisfragen A-06 bleiben von 4C unabhängig. Offen sind Dokumentarten und automatische Annahme.

## Warenbesitz und Berechtigung

Für die Beispiele gibt es die aktiven Fachbereiche A und B und mindestens einen darin
jeweils als qualifizierend bestätigten Artikel. Ein Besitz gilt im Test bereits als
nachgewiesen und aktiv. Welche Nachweise das Portal akzeptiert, klärt Q2.

| Fall | Partner aktiv | Grundschulung | Aktiver Besitz | Berechtigt für A |
|---|---|---|---|---|
| Gleicher Fachbereich | Ja | A | A | Ja |
| Besitz in anderem Fachbereich | Ja | A | B | Nein |
| Kein aktiver Besitz | Ja | A | Keiner | Nein |
| Keine Grundschulung | Ja | Keine | A | Nein |
| Inaktiver Partner | Nein | A | A | Nein |
| Krönchen abgelaufen | Ja | A | A | Ja |

Wenn der Artikel verschoben oder seine Qualifikation entfernt wird, bleibt der ursprünglich
gespeicherte Fachbereich nachvollziehbar. Ob der Besitz weiterhin berechtigt, klärt Q3.
Bei deaktiviertem Fachbereich gilt die vorläufige Annahme aus A-12. Wann ein aktiver Besitz
anfängt oder automatisch endet, bleibt in Q10 offen.

## Verkauf, Neuzuteilung und Rückabwicklung

1. Partner A verkauft einen einschulungspflichtigen Artikel an einen Kunden. Für den
   Prüffall steht eine Leistung fest. Bei Stückzahl größer eins oder einem Set entscheidet
   Q8, wie viele Leistungen entstehen und wann sie angelegt werden.
2. A ist im Fachbereich nicht berechtigt. Partner B wird zugeteilt. B kann anschließend
   durch Partner C ersetzt werden. Die Leistung behält dieselbe Kennung. Ein anderer
   Partner hat keinen Zugriff auf den Fall oder die Kundendaten.
3. Eine verspätete Bestätigung von B wird abgewiesen. C bestätigt mit dem vereinbarten
   Nachweis. Dieselbe Nachricht darf zweimal zugestellt werden. Der Empfänger verarbeitet
   die Bestätigung pro Firma und Leistungskennung einmal.
4. Der Verkaufsanteil bleibt A zugeordnet. Eine spätere Bonusbewegung gehört C und verweist
   auf die bestätigte Leistung. B erhält keinen Bonus. Die tatsächliche Freigabe berücksichtigt
   Zahlung und Abrechnung. Q8, P2 und P4 klären Auslöser, erneute Berechtigungsprüfung und Identität.
5. Bei einer Teilretoure bleibt die ursprüngliche Bewegung nachvollziehbar. Eine Korrektur
   verweist auf sie. P3 klärt Höhe, Zeitpunkt und Aufteilung der Korrektur.

**Mit Tobias abgleichen**

Der Auftrag liefert Firma, Auftrag, Position, Verkäufer, Fachbereich, Einschulungspflicht,
gegebenenfalls Setkomponente und angewendeten Eigenrabatt. Der Vorgang liefert Firma,
Leistungskennung, Auftragsbezug, ausführenden Partner, Bestätigungszeit und Nachweisstatus.
Partnerkonto und Person getrennt behandeln, bis P4 beantwortet ist.

## Übergabe an 4T.1 im Pilot vom 20.12.2026

Der interne Aufruf `CustomerInstructionService.result(companyId, caseId)` liefert bei einem offenen
Fall kein Ergebnis. Bei Abschluss enthält `original()` entweder die Durchführung mit Partner oder
`KEINE_BERECHTIGTE_PERSON` mit Grund und Zeitpunkt. Die Firma muss die Suche ausdrücklich beenden.
Ein berechtigter Ersatzpartner verhindert den Abschluss, auch wenn er gerade nicht erreichbar ist.

1. Dieselbe Meldung zweimal lesen. Der Schlüssel aus Firma, `serviceKey` (Auftrag:Position)
   und Meldungsart (Original oder Korrektur) bleibt gleich. 4T.1 muss diesen Schlüssel zusammen
   mit der Buchung atomar speichern und zuvor die Zahlung prüfen.
2. Nach `correctPilot` bleiben Original und separate `correction()` mit Grund, Zeitpunkt und
   Bearbeiter abrufbar. Die Korrektur sperrt weitere Freigaben. Wurde schon gebucht, kann 4T.1
   die ursprüngliche Bewegung über den Leistungsschlüssel finden. Andernfalls entfällt die Freigabe.
3. Der Pilot bietet einen Abruf. Automatische Zustellung, reale Zahlung und Gegenbuchung sind offen.
