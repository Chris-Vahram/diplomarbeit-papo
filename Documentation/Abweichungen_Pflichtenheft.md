# Abweichungen vom Pflichtenheft

Dieses Dokument sammelt bewusste Abweichungen der Umsetzung vom Gesamtpflichtenheft der Firma
(Version V1.2 vom 07.08.2026) und von der Test- und Änderungsliste vom 03.11.2026. Jede Abweichung hält fest,
worauf sie sich bezieht, was genau abweicht und warum wir uns dafür entschieden haben.

Die Originaldokumente liegen nicht im Repository (das Repository ist öffentlich). Firmenname, Personen und
Provisionssätze werden hier deshalb nicht genannt.

**Status-Werte:** *entschieden* (Team hat beschlossen) · *mit Firma abzustimmen* (Rückfrage über
Prof. Hammer offen) · *von Firma bestätigt*.

---

## A-01 — DOI: Teil-Löschung nach Fristablauf, Reminder und endgültige Löschung

| | |
|---|---|
| **Bezug** | Pflichtenheft §8.2 (DOI-Verfahren), §7.2 Schritt 4, Test T-03 |
| **Datum** | 30.11.2026 |
| **Status** | entschieden (Team); Reminder mit Firma abzustimmen |
| **Change** | `add-customer-double-opt-in` (umgesetzt 30.11.2026) |

**Vorgabe im Pflichtenheft**

- DOI-Status: `DOI_OFFEN`, `DOI_BESTAETIGT`, `DOI_ABGELAUFEN`, `GELOESCHT`.
- DOI-Frist: 14 Kalendertage ab Versand bzw. Erzeugung des Bestätigungslinks.
- Bei Fristablauf sind die vom Partner eingegebenen, *nicht mehr erforderlichen* Kundendaten zu löschen;
  die Löschung ist technisch zu protokollieren.
- T-03: „DOI nicht innerhalb 14 Tagen → keine verbindliche Bestellung; Daten werden gelöscht.“
- Ein Reminder nach Fristablauf ist nicht vorgesehen.

**Umsetzung**

```
 Anlage ──▶ DOI_OFFEN ──(Link ≤ 14 Tage)──▶ DOI_BESTAETIGT
               │
               │ 14 Tage ohne Bestätigung
               ▼
          DOI_ABGELAUFEN   nur Name + E-Mail bleiben, alle übrigen Daten gelöscht
               │  Partner sendet einmalig einen Reminder ──▶ Bestätigung ──▶ DOI_BESTAETIGT
               │                                             (Partner erfasst Restdaten neu)
               │ weitere 7 Tage ohne Bestätigung
               ▼
           GELOESCHT       alle personenbezogenen Daten gelöscht
```

**Was abweicht**

1. **Reminder (Erweiterung):** Nach Fristablauf kann der Partner dem Kunden einen Reminder mit neuem
   Bestätigungslink senden. Das Pflichtenheft kennt diesen Schritt nicht.
2. **Teil-Löschung statt Voll-Löschung nach 14 Tagen:** Beim Übergang auf `DOI_ABGELAUFEN` bleiben Name und
   E-Mail erhalten; alle übrigen Kundendaten werden gelöscht. Die vollständige Löschung (`GELOESCHT`) erfolgt
   7 Tage später, also spätestens 21 Tage nach der Anlage.
3. **Kürzere Frist für den Reminder-Link:** Der Reminder-Link gilt 7 Tage. Nach dem Wortlaut von §8.2 hätte
   ein neu erzeugter Link wieder 14 Tage Frist.

**Begründung**

- Kunden übersehen die DOI-Mail oft (Spam-Ordner, Urlaub). Ohne Reminder müsste der Partner den Kunden komplett
  neu anlegen und alle Daten erneut erfassen. Der Reminder vermeidet das und senkt die Zahl verlorener Neukunden.
- Die Teil-Löschung erfüllt §8.2: Gelöscht werden die *nicht mehr erforderlichen* Daten. Für den Reminder sind
  nur noch die E-Mail (Zustellung) und der Name (Ansprache in der Mail, Wiedererkennen in der Kundenliste des
  Partners) erforderlich. Adresse, Telefon und weitere Angaben werden sofort gelöscht.
- Diese Begründung gilt nur, weil es den Reminder gibt. Ohne Reminder wäre nach Fristablauf nichts mehr
  erforderlich und alles sofort zu löschen.
- Die Reminder-Frist von 7 Tagen ist strenger als 14 Tage und begrenzt, wie lange Name und E-Mail ohne
  Bestätigung gespeichert bleiben.
- Die Bestellsperre bleibt unverändert: Weder in `DOI_OFFEN` noch in `DOI_ABGELAUFEN` ist eine verbindliche
  Bestellung möglich (§8.2, BR-07).
- Beide Löschschritte werden technisch protokolliert. Das Ermächtigungsprotokoll (Partner-ID, Zeitpunkt,
  Vorgangs-ID, Version des Checkbox-Textes) enthält keine Kundendaten und bleibt erhalten.

**Auslegung von T-03:** „Daten werden gelöscht“ ist mit der Teil-Löschung nach 14 Tagen erfüllt; die
vollständige Löschung folgt nach 21 Tagen.

**Rückfrage an die Firma:** Ist ein einmaliger Reminder nach Fristablauf erwünscht, auch aus Datenschutzsicht?
Falls nein, entfallen Reminder und Teil-Löschung: Nach 14 Tagen werden alle Daten gelöscht (`GELOESCHT`).

**Restdaten nach Reminder-Bestätigung:** Der Partner erfasst die gelöschten Daten (Adresse, Telefon usw.)
über den bestehenden Bearbeiten-Dialog erneut. Erst danach ist der Kunde wieder bestellbar. Eine öffentliche
Eingabemaske für Endkunden ist damit nicht nötig; ein eigenes Endkundenkonto bleibt einer späteren Stufe
vorbehalten.

---

## A-02 — Kunden-Mindestdaten nur teilweise umgesetzt

| | |
|---|---|
| **Bezug** | Pflichtenheft §8.3 (Mindestdaten Neukunde) |
| **Datum** | 30.11.2026 |
| **Status** | **geschlossen** am 15.12.2026 durch `add-customer-master-data`; Restpunkte in A-09 |
| **Change** | `add-customer-double-opt-in` (umgesetzt 30.11.2026), `add-customer-master-data` |

**Vorgabe im Pflichtenheft:** Pflichtfelder Anrede, Vorname, Nachname, E-Mail, Telefon, Rechnungsadresse,
Land, Sprache, zugeordnete Partner-ID, DOI-Status und Frist, Anlagedatum; Lieferadresse bei Abweichung.

**Was abweicht:** Mit dem DOI-Change wird nur die **E-Mail** zusätzlich zum Pflichtfeld (bei Neuanlage und
beim Bearbeiten von Portal-Kunden). Anrede, Vorname und Telefon als Pflicht, Land, Sprache und eine
abweichende Lieferadresse fehlen vorerst.

**Begründung:** Für das DOI-Verfahren ist nur die E-Mail zwingend. Die übrigen Felder werden gesammelt mit dem
Kundentyp Privat/Firma (Test- und Änderungsliste Punkt 16) in einem eigenen Change umgesetzt, damit der
DOI-Change klein und prüfbar bleibt. Die Abweichung ist vorläufig.

**Schließung:** Seit `add-customer-master-data` sind Kundentyp, Anrede, Vorname, Nachname, E-Mail, Telefon,
Rechnungsadresse mit Land und Sprache bei Anlage und Bearbeitung von Portal-Endkunden Pflicht; eine abweichende
Lieferadresse ist möglich, das Anlagedatum wird gespeichert. Was davon noch abweicht, steht in A-09.

---

## A-03 — Bestandskunden gelten als bestätigt

| | |
|---|---|
| **Bezug** | Pflichtenheft §8.2, BR-06, BR-07 |
| **Datum** | 30.11.2026 |
| **Status** | entschieden (Team, Chris zugestimmt); vor echten Daten erneut prüfen |
| **Change** | `add-customer-double-opt-in` (umgesetzt 30.11.2026) |

**Vorgabe im Pflichtenheft:** Neukundenanlage erfordert Ermächtigung und DOI; ohne DOI keine verbindliche
Bestellung. Zu Kunden, die vor Einführung des DOI angelegt wurden, sagt das Pflichtenheft nichts.

**Was abweicht:** Kunden, die vor dem DOI-Change angelegt wurden, erhalten den Status `DOI_BESTAETIGT` mit der
Kennzeichnung „Bestand vor DOI“, ohne dass sie ein DOI durchlaufen haben.

**Begründung:** Im System liegen derzeit nur Demo-Daten. Ein nachträgliches DOI für Demo-Kunden würde die
Demo sperren, ohne fachlichen Nutzen. Vor der Übernahme echter Kundendaten ist zu entscheiden, wie Bestandskunden
behandelt werden (Punkt der Checkliste „Vor echten Daten“).

---

## A-04 — Artikelstamm: Preiszone nach Lieferland nur AT/DE, weitere §5.1-Felder später

| | |
|---|---|
| **Bezug** | Pflichtenheft §5.1, §5.2, §5.4 |
| **Datum** | 04.12.2026, ergänzt 15.12.2026 |
| **Status** | vorläufig (Chris entschieden); Zonenwahl mit Firma abzustimmen |
| **Change** | `extend-article-master`, `snapshot-order-addresses` |

**Vorgabe im Pflichtenheft:** Nettopreis je Preiszone (mindestens AT und DE, igL/Reverse Charge je Geschäftsfall),
MwSt. je Land, dazu Provisionsmodell, Einschulung erforderlich, Besitz qualifiziert, Gutschein/Aktion, Shopstatus
mit Gültigkeit, Seriennummernführung und maximale Warenkorbmenge je Artikel.

**Was abweicht:** Umgesetzt sind Artikelnummer, Nettopreis und Steuersatz AT (Pflicht) und DE (optional), PP, QP,
Produktgruppe A–E, Produktkategorie (über die bestehenden Artikelkategorien) und Fachbereich (Katalog je Firma).
Seit `snapshot-order-addresses` (15.12.2026) wählt jede Portalbestellung die Zone nach dem **Lieferland** des
Endkunden: `DE` bei Lieferadresse in Deutschland, sonst `AT`; die Zone wird an der Bestellung gespeichert. Artikel
ohne DE-Preis sind für solche Endkunden nicht bestellbar („Kein Preis für Deutschland“). Shopbestellungen bleiben in
Zone AT. Die Provision bleibt ein Prozentsatz vom Bestellwert, bei Zone DE also vom Wert in DE-Preisen.
igL/Reverse Charge, die Steuermatrix und die übrigen genannten Felder fehlen. Bestehende Artikel erhalten
vorläufige Nummern `PAPO-<id>`.

**Begründung:** Lieferland statt Rechnungsland ist eine Arbeitsannahme: Bei Waren an Privatkunden zählt in der
Regel der Bestimmungsort, und so bleibt auch eine Lieferung an eine andere Adresse richtig bepreist. Der Shop zeigt
öffentlich AT-Bruttopreise; Shopbestellungen bleiben daher in Zone AT, auch mit Land Deutschland. Provisionsmodell und
Einschulungsfelder gehören zu 4T.1 und 4C, die übrigen Felder sind in der Aufgabenliste unter „Später“ geplant.
Ohne BMD-Beispieldatei ist das Format der Artikelnummer eine Annahme (Buchstaben, Ziffern, `-`, `.`, `/`,
höchstens 30 Zeichen).

**Rückfragen an die Firma:**

1. Bestimmt das Rechnungsland oder das Lieferland die Preiszone einer Bestellung?
2. Wird die Provision bei Bestellungen nach Deutschland vom Wert in DE-Preisen berechnet?

---

## A-05 — UID optional, eine Steueridentifikation bleibt Pflicht

| | |
|---|---|
| **Bezug** | Test- und Änderungsliste vom 03.11.2026, Punkt 10 (UID bei Partneranlage optional) |
| **Datum** | 04.12.2026 |
| **Status** | mit Firma abzustimmen |
| **Change** | `quick-fixes` (umgesetzt 04.12.2026) |

**Vorgabe der Firma:** Die UID soll bei der Partneranlage optional sein, weil nicht jeder Partner eine UID hat.

**Umsetzung:** Die UID ist optional: Statt der UID kann die Steuernummer des Finanzamts angegeben werden
(Steuerart „Steuernummer (Finanzamt)“). Das Formular für Partner und Firmenprofil zeigt dazu den Hinweis
„Keine UID (z. B. Kleinunternehmer)? Steuernummer des Finanzamts wählen.“

**Was abweicht:** Eine der beiden Angaben – UID oder Steuernummer – bleibt Pflicht. Ein Partner ganz ohne
Steueridentifikation kann nicht angelegt werden (Formular, Backend-Prüfung und Import).

**Begründung:**

- Der Change `add-business-tax-identifiers` (15.09.2026) hat für Firma und Partner eine einheitliche,
  verpflichtende Steueridentifikation eingeführt. Er geht bewusst nicht davon aus, dass jedes österreichische
  Unternehmen eine UID hat, und erlaubt deshalb schon damals die Steuernummer als eigene Steuerart. Dem Wunsch
  der Firma ist damit inhaltlich entsprochen; neu ist nur, dass das Formular diesen Weg sichtbar erklärt.
- Eine ganz leere Angabe würde Backend-Prüfung, Datenbank-Pflichtfelder, Startmigration und Import betreffen.
  Das wäre ein eigener, größerer Change und soll nur auf ausdrücklichen Wunsch der Firma erfolgen.
- Die Aussage „Kleinunternehmer haben meist keine UID“ ist allgemeines Wissen und keine Steuerberatung; sie steht
  in der Oberfläche nur als Beispiel.

**Rückfrage an die Firma:** Reicht es, dass statt der UID die Steuernummer angegeben werden kann? Falls auch
Partner ganz ohne Steueridentifikation angelegt werden sollen, wird das in einem eigenen Change umgesetzt.

## A-06 — Nachweise durch die Firma: ein aktueller Nachweis je Partner

| | |
|---|---|
| **Bezug** | Test- und Änderungsliste vom 03.11.2026, Punkt 12 (Nachweise durch die Firma hochladen) |
| **Datum** | 10.12.2026 |
| **Status** | mit Firma abzustimmen |
| **Change** | `add-company-trade-proof-upload` |

**Vorgabe der Firma:** Die Firma soll Gewerbescheine und andere Nachweise selbst hochladen und einem Partner
zuordnen können, zum Beispiel bei Zusendung per E-Mail oder bei einem technischen Uploadproblem.

**Umsetzung:** Die Firma lädt im Dialog „Nachweis“ der Partnerverwaltung den Gewerbeberechtigungsnachweis für einen
eigenen Partner hoch oder ersetzt ihn, auch für deaktivierte Partner. Firma und Partner sehen, dass der Nachweis von
der Firma stammt. Danach prüft die Firma ihn wie jeden neuen Nachweis.

**Was abweicht:** Je Partner gibt es weiterhin genau einen aktuellen Nachweis, ohne Dokumentarten und ohne Historie.
Mehrere „andere Nachweise“ nebeneinander sind nicht möglich. Ein von der Firma hochgeladener Nachweis ist nicht
automatisch akzeptiert.

**Begründung:** Der bestehende Nachweis-Baustein (`add-partner-trade-proof`) speichert bewusst nur das aktuelle
Dokument. Welche weiteren Nachweise es gibt und ob sie getrennt verwaltet werden müssen, ist nicht festgelegt.

**Rückfrage an die Firma:** Welche Nachweise neben dem Gewerbeschein braucht es, und müssen sie gleichzeitig
gespeichert sein? Soll ein Nachweis, den die Firma selbst hochlädt, sofort als akzeptiert gelten?

## A-07 — Bestätigung vor dem Absenden: Sie-Form und Wortlaut der Checkboxen 2 und 3

| | |
|---|---|
| **Bezug** | Pflichtenheft V1.2 §7.2 Schritt 9, §7.2.1, BR-36, T-25; Test- und Änderungsliste vom 03.11.2026, Punkt 6 |
| **Datum** | 12.12.2026 |
| **Status** | mit Firma abzustimmen |
| **Change** | `order-confirmation-with-legal-consent` |

**Vorgabe der Firma:** Vor jeder Bestellung eines Partners im Namen eines Endkunden bestätigt der Partner mit drei
Pflicht-Checkboxen, dass er an eine fremde Adresse bestellen darf, dass der Endkunde über das Widerrufsrecht
informiert wurde und dass der Endkunde die AGB akzeptiert hat. Der Wortlaut im Pflichtenheft ist in Du-Form gehalten.

**Umsetzung:** Die Übersicht vor „Bestellung aufgeben“ und der Firmendialog „Bestellung manuell anlegen“ zeigen
Rechnungs- und Lieferadresse, Warenkorb, Hinweistext und drei Checkboxen in Sie-Form:

1. „Ich bestätige, dass ich zur Bestellung an eine fremde Adresse berechtigt bin.“
2. „Der Endkunde wurde über die Widerrufsbelehrung informiert.“
3. „Der Endkunde hat die AGB akzeptiert.“

Erst nach allen drei Häkchen kann bestellt werden; der Server prüft das ebenfalls. Jede Bestellung erhält ein
Bestätigungsprotokoll mit Rolle, Login, Zeitpunkt und den Fassungen von Hinweistext, AGB und Widerrufsbelehrung.

**Was abweicht:** Die gesamte Oberfläche verwendet die Sie-Form; die Checkboxen 2 und 3 sind daher sprachlich an die
übrige Oberfläche angepasst. Inhaltlich entsprechen sie der Vorgabe.

**Begründung:** Einheitliche Ansprache im Portal. Der Wortlaut steht an einer Stelle im Code und hat eine eigene
Versionskennung; eine Änderung ist ohne Umbau möglich.

**Rückfrage an die Firma:** Passt der Wortlaut in Sie-Form, oder soll ein anderer Wortlaut verwendet werden?

## A-08 — Rechtstexte in der Bestellbestätigung als Link statt als Anhang

| | |
|---|---|
| **Bezug** | Test- und Änderungsliste vom 03.11.2026, Punkt 6 (Bestätigung „inkl. der geltenden AGB“) |
| **Datum** | 12.12.2026 |
| **Status** | mit Firma abzustimmen |
| **Change** | `order-confirmation-with-legal-consent` |

**Vorgabe der Firma:** Der Endkunde erhält nach Bestelleingang eine Bestätigung einschließlich der geltenden AGB.

**Umsetzung:** Die Bestellbestätigung enthält den Abschnitt „Rechtstexte zu Ihrer Bestellung“ mit Links auf AGB und
Widerrufsbelehrung genau in der Fassung, die bei der Bestellung galt. Jede Fassung wird unveränderlich gespeichert und
ist ohne Login unter `/rechtstexte/<art>/<fassung>` abrufbar, mit „Drucken / Als PDF speichern“ und „Herunterladen“.
Solange die Firma keinen Rechtstext hinterlegt hat, zeigen Übersicht, Rechtstext-Seite und Mail einen
Platzhalter-Hinweis.

**Was abweicht:**

- Die Texte werden verlinkt und nicht als Anhang oder im Mailtext mitgeschickt. Ob ein Link als dauerhafter Datenträger
  im Sinn des Fernabsatzrechts ausreicht, ist rechtlich nicht geklärt.
- Fassungen, die schon vor dieser Umsetzung ersetzt waren (zum Beispiel aus Ermächtigungen bei der Endkunden-Anlage),
  sind nicht gespeichert und daher nicht abrufbar.

**Begründung:** Ein Link auf eine unveränderliche Fassung hält die Mail kurz und zeigt immer genau die bestätigte
Fassung. Ein Anhang lässt sich später ohne Änderung des Datenmodells ergänzen, weil jede Fassung über ihre Kennung
auffindbar ist.

**Rückfrage an die Firma:** Reicht der Link auf die gespeicherte Fassung, oder sollen AGB und Widerrufsbelehrung als
Anhang (Text oder PDF) mitgeschickt werden?

---

## A-09 — Kundenstammdaten: nur AT/DE, Sprache nur gespeichert, keine UID bei Firmenkunden

| | |
|---|---|
| **Bezug** | Pflichtenheft §8.3 (Mindestdaten Neukunde), Test- und Änderungsliste vom 03.11.2026, Punkt 16 |
| **Datum** | 15.12.2026 |
| **Status** | entschieden (Team); mit Firma abzustimmen |
| **Change** | `add-customer-master-data` |

**Vorgabe:** Neukunden erhalten Anrede, Vor- und Nachname, E-Mail, Telefon, Rechnungsadresse, Lieferadresse bei
Abweichung, Land, Sprache und Anlagedatum. Ein Endkunde kann eine Firma sein (Kundentyp, Firmenname,
Kontaktperson).

**Was abweicht:**

- **Land:** Auswahl nur „Österreich“ und „Deutschland“, gespeichert als `AT`/`DE`. Andere Länder sind nicht wählbar.
  Seit `snapshot-order-addresses` gilt das auch für Shop-Kasse und Shop-Kundenkonto; eindeutige Ländertexte
  bestehender Shopkunden wurden übernommen. Wer außerhalb von Österreich und Deutschland wohnt, kann im Shop nicht
  bestellen.
- **Sprache:** „Deutsch“ oder „Englisch“ wird nur gespeichert und angezeigt; Mails und Seiten bleiben deutsch.
- **Firmenkunden:** keine UID-Nummer, kein Reverse-Charge; die Kontaktperson ist immer Pflicht.
- **Bestandskunden:** Fehlende Anrede, Telefon, Sprache oder ein unklares Land werden nicht erfunden. Die Übersicht
  zeigt „Angaben ergänzen“, Bestellungen bleiben möglich; beim nächsten Bearbeiten sind die Felder Pflicht.
  Eindeutige Ländertexte („Österreich“, „Deutschland“ und Varianten) wurden automatisch übernommen, Bestandskunden
  zeigen beim Anlagedatum „vor Einführung erfasst“.
- **Lieferadresse:** Seit `snapshot-order-addresses` (15.12.2026) speichert jede Bestellung Name und Adressen des
  Endkunden beim Absenden; spätere Änderungen am Endkunden wirken nur auf neue Bestellungen (siehe A-10).

**Begründung:** Die Firma beliefert nach bisherigem Stand Österreich und Deutschland; Preiszonen gibt es nur für AT und
DE (A-04). Übersetzte Inhalte, UID-Prüfung und Reverse-Charge wären eigene, größere Changes ohne geklärte Vorgaben.

**Rückfragen an die Firma:**

1. Werden Endkunden außerhalb von Österreich und Deutschland beliefert, im Portal oder im Webshop?
2. Soll die Sprache später Mails und Belege beeinflussen?
3. Braucht es bei Firmenkunden eine UID-Nummer (z. B. für Reverse-Charge)?

---

## A-10 — Bestandsbestellungen: Kundendaten aus dem Stand bei Einführung

| | |
|---|---|
| **Bezug** | Test- und Änderungsliste vom 03.11.2026, Punkt 16 (Kundendaten korrekt in Bestellung und Rechnungsadresse) |
| **Datum** | 15.12.2026 |
| **Status** | entschieden (Team) |
| **Change** | `snapshot-order-addresses` |

**Vorgabe:** Kundentyp, Firmenname, Kontaktperson und Rechnungsadresse sollen korrekt in die Bestellung übernommen
werden.

**Umsetzung:** Jede neue Bestellung speichert beim Absenden Kundentyp, Firmenname, Anrede, Vor- und Nachname,
Rechnungsadresse und Lieferadresse (die Rechnungsadresse, wenn keine eigene Lieferadresse besteht). Ansichten,
Beleg, Mails, CSV-Export und Shop-Bestellansichten lesen diese Werte. E-Mail und Telefon werden weiter aus dem
Endkunden gelesen.

**Was abweicht:** Bestellungen von vor der Änderung hatten keine eigenen Kundendaten. Sie wurden beim ersten Start
einmalig mit den **damals aktuellen** Daten des Endkunden und der Zone AT befüllt. Wurde ein Endkunde davor
geändert, zeigt eine alte Bestellung diese geänderten Daten, nicht den historischen Stand. Bestellungen, deren
Endkunde keine Adresse mehr hat (abgelaufenes DOI), zeigen „Adresse nicht gespeichert“. Positionen, Summen und
Provisionen blieben unverändert.

**Begründung:** Der historische Stand ist nirgends gespeichert und lässt sich nicht rekonstruieren; auf der VM gibt es
nur Demodaten.

---

## A-11 — Endkundenverwaltung der Firma: ohne Zuteilung, Löschen und vollständiges Protokoll

| | |
|---|---|
| **Bezug** | Pflichtenheft §4 (Rolle Firmen-Backend, Zugriffsschutz), §14, §15; Test- und Änderungsliste vom 03.11.2026, Punkt 4 |
| **Datum** | 15.12.2026 |
| **Status** | umgesetzt am 15.12.2026 (Team entschieden); Rückfragen mit Firma abzustimmen |
| **Change** | `company-endcustomer-overview` |

**Vorgabe:** Die Firma braucht eine Übersicht über alle registrierten Endkunden: suchen, einsehen und bei Bedarf
bearbeiten, mit DOI-Status und Zuordnung zum Partner (Punkt 4). Nach §4 umfasst die Rolle der Firma
„Gesamtverwaltung, Freigaben, Zuteilungen, Korrekturen, Statusänderungen, Regelpflege und Protokolle“. Der Zugriff
eines Partners auf fremde Endkunden ist zu verweigern und zu protokollieren.

**Umsetzung:** Die Firmenseite „Endkunden“ zeigt alle Portal- und Shop-Endkunden der eigenen Partner mit Suche,
Filtern nach Partner, DOI-Status und Herkunft sowie einer Detailansicht (Stammdaten, Adressen, Partner, DOI-Verlauf,
Ermächtigung, Bestellungen). Die Firma bearbeitet Portal-Endkunden mit denselben Pflichtfeldern und Regeln wie der
Partner; eine geänderte E-Mail startet das DOI neu. Am Endkunden wird gespeichert, wann zuletzt geändert wurde und
ob von der Firma oder vom Partner.

**Was abweicht:**

1. **Keine Zuteilung:** Ein Endkunde kann nicht auf einen anderen Partner umgehängt werden; der Partner wird nur
   angezeigt.
2. **Kein Löschen durch die Firma:** Löschen bleibt dem Partner vorbehalten (nur ohne Bestellungen) und den
   automatischen DOI-Löschschritten.
3. **Kein vollständiges Änderungsprotokoll:** Gespeichert wird nur die letzte Änderung (Zeitpunkt, Firma oder
   Partner, Login), nicht die alten und neuen Werte.
4. **Abgewiesene Zugriffe werden nicht protokolliert:** Ein Partner erhält bei fremden Endkunden weiterhin
   „Kunde nicht gefunden“; ein Eintrag darüber wird nicht geschrieben.
5. **Shop-Endkunden nur lesbar:** Shop-Endkunden pflegen ihre Daten über ihr Kundenkonto; die Firma kann sie nur
   ansehen.
6. **Abgelaufene Endkunden gesperrt:** Endkunden mit abgelaufenem DOI kann auch die Firma nicht bearbeiten; der
   Weg zurück führt über die Erinnerung des Partners (A-01).

**Begründung:** Punkt 4 verlangt Suchen, Einsehen und Bearbeiten; die Zuordnung soll „ersichtlich“ sein. Ein
Umhängen berührt bestehende Bestellungen, Provisionen und die Sichtbarkeit beim bisherigen Partner (BR-05) und
braucht dafür Regeln der Firma. Ein vollständiges Protokoll mit Feldwerten speichert zusätzliche Personendaten und
braucht eine Aufbewahrungsregel, die nicht vorliegt. Die Angabe der letzten Änderung macht Korrekturen der Firma für
den Partner sichtbar, ohne neue Personendaten anzulegen.

**Rückfragen an die Firma:**

1. Soll die Firma Endkunden einem anderen Partner zuteilen können? Wenn ja: Bleiben bestehende Bestellungen und
   Provisionen beim bisherigen Partner?
2. Reicht die Angabe „zuletzt geändert von Firma/Partner am …“, oder wird ein vollständiges Änderungsprotokoll mit
   alten und neuen Werten gebraucht? Wie lange wäre es aufzubewahren?
3. Sollen abgewiesene Zugriffe von Partnern auf fremde Endkunden protokolliert werden, und wer wertet dieses
   Protokoll aus?
4. Soll die Firma Endkunden löschen können, zum Beispiel auf Wunsch des Endkunden?

---

## A-12 — Schulungsstand und Einschulungsberechtigung

| | |
|---|---|
| **Bezug** | Pflichtenheft §11 und §15, Modul B |
| **Datum** | 15.12.2026 |
| **Status** | mit Firma abzustimmen |
| **Change** | `add-partner-training-model` (4C, Teil A umgesetzt in PR #97) |

**Vorgabe:** Für die Einschulungsberechtigung braucht ein aktiver Partner eine Grundschulung und
qualifizierende Ware im selben Fachbereich. Das Krönchen zeigt den aktuellen Schulungsstand an.

**Pilotentscheidungen von Chris vom 18.12.2026.** Die Firma soll Besitz manuell prüfen, die
Belegreferenz speichern und Beginn und Ende erfassen. Eigenbestellung und Leihe erzeugen im Pilot
keinen Besitz. Wenn sich Fachbereich, Qualifikation oder Aktivität ändern, bleibt die Historie
erhalten. Betroffener Besitz begründet bis zur Prüfung keine neue Zuteilung. Die Firma klärt
akzeptierte Belege und die Wiederfreigabe für den Echtbetrieb. Im lokal umgesetzten Pilot erfolgt die erneute Prüfung durch Beenden des alten Eintrags und Erfassen eines neuen. Die Prüfsperre bleibt bei Rückänderungen erhalten.

4C.2 wird für Einzelartikel mit Menge eins anhand von Testaufträgen vorbereitet. Die Firma teilt
Ersatz zu. Der persönliche Nachweis bleibt vor dem Echtbetrieb zu klären. Provisionsfälle werden
mit Testdaten vorbereitet. Eine echte Bonusbuchung setzt die Firmenentscheidung voraus.
Im lokalen 4C.2-Pilot werden synthetische Person und Belegreferenz bei Bestätigung gemeinsam
gespeichert. Wiederholte identische Bestätigungen ergeben dieselbe Übergabe. Nach Bestätigung
ist eine Neuzuteilung vorläufig gesperrt. Die Firma klärt das Verfahren für nachträgliche
Korrekturen und die akzeptierte persönliche Bestätigung. Produktive Auftragsdaten,
Kundenmail und Bonusbuchung sind noch nicht angebunden.

Chris hält für die laufende Schulungsverwaltung an der bisherigen 365-Tage-Grenze, Firmenpflege
und Grundschulung spätestens am Tag der Wiederholung fest. Die [Entscheidungen und offenen
Freigaben](Prueffaelle_Einschulung.md#pilotentscheidungen-von-chris-am-18122026) gelten für die
Pilotplanung.

**Teil A:** Nur die Firma kann im Dialog „Schulungen“ für eigene Partner Grundschulungen und Wiederholungen
erfassen und Fehleinträge löschen. Neue Einträge benötigen einen aktiven Fachbereich und dürfen nicht in der
Zukunft liegen. Vorhandene Schulungen bleiben bei Deaktivierung des Fachbereichs sichtbar.

Vorläufig setzt jede Wiederholung eine Grundschulung im selben Fachbereich am selben Tag oder früher voraus.
Das Portal verhindert Löschungen, die diese Regel verletzen. Bei einer Wiederholung vor höchstens 365 Tagen
zeigt das Portal „Aktuell (Krönchen)“, danach wieder „Grundschulung“. Maßgeblich ist das Datum in Wien.

**Stand.** Die beiden Artikelmerkmale aus B1 sind seit PR #104 live. B2 umfasst die Besitzpflege
und die Berechnung der Berechtigung. 4C.2 kann mit Testaufträgen parallel zu 4T.1 vorbereitet werden.
Echte Aufträge und der Bonus brauchen die abgestimmten Schnittstellen. Öffentliche Symbole gehören
zu 5T.1. Das Krönchen hat gemäß BR-13 keinen Einfluss auf die Berechtigung.

Die [Fragen an die Firma](Fragen_an_die_Firma.md) bleiben bis zur Firmenantwort offen. Für die
Übergabe zwischen 4C.2 und 4T.1 sind diese Punkte vorgesehen:

- Q8. Auftrag, Position und gegebenenfalls Setkomponente beim Kauf festhalten. Pro relevanter Leistung
  eine stabile Kennung verwenden, auch bei Neuzuteilung. Wie viele Leistungen bei mehreren Geräten
  entstehen, ist offen. Keine automatische Bonusfreigabe aus der Zuteilung.
- Die Provisionslogik bleibt bei Tobias. Chris liefert den bestätigten Durchführungsvorgang.
  Beide können ihre Teile mit Testfällen vorbereiten. Eine echte Bonusbuchung erfordert die geklärten
  Regeln für Leistung, Empfänger, Zahlung und Korrekturen. Sie bleibt im Aufgabenplan separat.
- P4. Ein gemeinsames Partnerkonto belegt den Betrieb. Die Identität der ausführenden Person lässt sich
  daraus allein nicht ableiten. Vor der Bestätigung und Bonusübergabe die Nachweispflicht klären.

**Pilotentscheidung von Chris am 20.12.2026, Firmenfreigabe offen.** Die Firma beendet die
Suche ausdrücklich mit Grund. Das System prüft alle infrage kommenden Partner der Firma erneut.
Bloße Nichterreichbarkeit genügt nicht. Zeitpunkt und Bearbeiter bleiben erhalten. Die Firma kann
eine Bestätigung oder einen erfolglosen Abschluss einmal mit Grund korrigieren. Das Original bleibt
erhalten. Weitere Freigaben sind gesperrt. 4T.1 prüft Zahlung und verarbeitet jede Meldung einmal.
Die Entscheidungen über tatsächliche Poolzuführung und Gegenbuchung bleiben bei der Firma (A-13, P3).

**Change A vom 21.12.2026, nur für interne Tests.** Chris erlaubt die ausdrückliche
Fallanlage aus gespeicherten Testbestellungen. Ein Einzelartikel muss im Test bestätigt sein
und Menge eins haben. Bei Eigenbedarf mit Nullrabatt oder fehlender Rabattangabe bleibt die
Entscheidung offen. Die produktive Anlage und die Behandlung von Sets warten auf Q8.
Synthetische Fälle und gespeicherte Testfälle haben getrennte Leistungskennungen.

**Ergänzende lokale Pilotentscheidung von Chris am 22.12.2026.** Der Bestellanschluss soll
bei allen drei Bestellwegen mit ausdrücklich bestätigten Test-Einzelartikeln und Menge eins
auslösen. Nullrabatt und fehlender Rabatt bleiben bei Eigenbedarf ungeklärt. Der berechtigte
Verkäufer wird bevorzugt, sonst wählt das System unter den berechtigten Ersatzpartnern derselben
Firma und desselben Fachbereichs den Partner mit den wenigsten offenen Zuteilungen aus dem
lokalen Bestelltest. Bei Gleichstand entscheidet die niedrigste Partner-ID. Manueller Ersatz
durch die Firma bleibt möglich. Ohne berechtigten Partner bleibt der Vorgang zur Bearbeitung offen.
Die automatische Anlage ist für ausdrücklich freigegebene lokale Testartikel umgesetzt und
am 22.12.2026 mit 28 gezielten und 613 Gesamtprüfungen abgenommen. Im gepackten Normalbetrieb
bleibt die Automatik aus. Nächster Schritt ist die Firmenverwaltung B, anschließend Partnerablauf
und Nachweis C sowie Kundenmail D. Q8, P2 und die Herkunft der produktiven Leistungskennung
bleiben vor Echtbetrieb mit Firma und Tobias zu klären. P4 bleibt vor echtem Identitätsnachweis offen.

**Prüffall für die Abstimmung:** A verkauft, B wird zugeteilt, C übernimmt und bestätigt. A behält
den Verkaufsanteil. B erhält keinen Bonus. Die Bestätigung von C darf auch bei doppelter Übermittlung
höchstens eine endgültige Bonusfreigabe auslösen. Eine spätere Retoure muss derselben Leistung
zugeordnet werden können. Die Höhe der Korrektur ist fachlich zu klären.

**Change B vom 22.12.2026, nur lokal.** Die Firma verwaltet Fälle aus lokalen Testbestellungen auf der Seite
„Einschulungen“: zuteilen oder ersetzen, ohne berechtigte Person abschließen, einmal korrigieren. Ein Grund beim
Zuteilen ist freiwillig. Das Falldetail zeigt Name und Lieferadresse aus der gespeicherten Bestellung. Außerhalb
des Entwicklungs- und Testbetriebs ist die Funktion gesperrt. P2 und Q8 bleiben für den Echtbetrieb offen.

**Change C vom 22.12.2026, nur lokal (Pilotannahmen von Chris).** Der zugeteilte Partner nimmt den Fall an, trägt
optional einen Termin ein und bestätigt die Durchführung im Onlineformular oder mit hochgeladenem Papierformular
(PDF, JPEG oder PNG). Er gibt dabei den Namen der ausführenden Person ein. Das gemeinsame Partnerkonto beweist deren
Identität nicht, P4 bleibt offen. Bis zur Bestätigung kann die Firma neu zuteilen. Der Partner sieht Name und
Lieferadresse des Endkunden, die Telefonnummer ab der Annahme. Ablehnen kann er nicht, er wendet sich an die Firma. §11.5 wird vereinfacht
abgebildet: „Durchgeführt“ und „Nachweis vorhanden“ fallen zusammen, weil die Bestätigung nur mit Nachweis möglich ist.
Aufbewahrungsfristen sind nicht festgelegt.

**Change D vom 22.12.2026, nur lokal (Entscheidungen von Chris).** Nach der Bestätigung bekommen Endkunde und Firma
eine E-Mail, der Endkunde mit Bemerkung und Papierformular. Das Partnerformular weist darauf hin. Nach einer Korrektur
erhält der Endkunde eine Korrekturmail an seine aktuelle Adresse, wenn die erste Mail versendet wurde oder die Zustellung
unklar ist; die Firma entscheidet je Fall, ob der Grund enthalten ist. Der optionale Link zur Gegenbestätigung (§11.6)
fehlt noch. Texte und Weitergabe des Papierformulars sind vor dem Echtbetrieb mit der Firma abzustimmen.

---

## A-13 — Bonuspool: Qualifikation und Zuführung

| | |
|---|---|
| **Bezug** | Pflichtenheft §4, §10.5, §11.3, §11.4, §14, §15; BR-12, BR-15, BR-16, BR-22, T-06 |
| **Datum** | 17.12.2026 |
| **Status** | entschieden (Team); Rückfragen mit Firma abzustimmen; Pool-Konto umgesetzt (19.12.2026) |
| **Change** | `add-career-levels-and-commission-ledger` (4T.1) |

**Vorgabe:** Bonusanteile, die „aufgrund nicht erreichter Partnerqualifikationen“ nicht an einen Partner ausgezahlt
werden, sammelt die Firma in einem nachvollziehbaren Bonuspool. Zuführung, Verwendung und Saldo müssen getrennt
auswertbar sein. Der Pool kann Wettbewerbe und Incentives finanzieren.

**Was im Pflichtenheft geklärt ist:**

- **Einschulungsberechtigt** (§11.3, BR-12) ist ein Partner je Fachbereich, wenn er die Grundschulung hat,
  qualifizierende Ware aus demselben Fachbereich aktiv besitzt und sein Partnerstatus aktiv ist. Das Krönchen zählt
  nicht.
- **Empfänger des Einschulungsbonus** (§11.4, BR-15) ist die berechtigte Person, die die Einschulung durchführt. Ist
  der Verkäufer nicht berechtigt, muss eine andere berechtigte Person ausgewählt werden (T-06).

**Was nicht geklärt ist:** „Partnerqualifikation“ in §10.5 und BR-22 ist nirgends definiert. Gemeint sein kann die
Einschulungsberechtigung oder das Erreichen einer Karrierestufe. Der Einschulungsbonus ist der einzige Bonus, den das
Pflichtenheft genau beschreibt; für ihn verlangt §11.4 aber zuerst eine andere berechtigte Person und nennt den Pool
nicht.

**Geplante Umsetzung (Team):**

- Ist niemand für einen Bonus qualifiziert, wird der Geldbetrag dem Pool gutgeschrieben.
- Der Pool ist die letzte Station: Ist der Verkäufer nicht berechtigt, bleibt der Bonus offen, bis eine andere
  berechtigte Person zugeteilt ist oder die Firma den Einschulungsvorgang mit Grund auf „Keine berechtigte Person“
  setzt (T-06). Erst dieser Abschluss führt den Bonus dem Pool zu.
- Der Pool ist ein Konto im Profil der Firma, eines je Firma. Jede Zuführung, Verwendung und Korrektur ist eine eigene
  Buchung mit Zeitpunkt, Betrag und Grund. Buchungen werden nicht überschrieben.
- Stand und Verlauf sieht nur die Firma (§14). Partner haben keine Einsicht.

**Vorschlag, noch nicht entschieden:**

- Die Berechtigung wird nicht als Häkchen am Partner gespeichert, sondern je Fachbereich aus Schulung, Warenbesitz und
  Partnerstatus berechnet. Die Bonusbuchung hält das Ergebnis und den fehlenden Punkt fest.

**Abhängigkeit:** Warenbesitz und Berechtigung sind umgesetzt (A-12), der Einschulungsvorgang läuft als Pilot
(4C.2). `add-career-levels-and-commission-ledger` ergänzt den Endstatus „Keine berechtigte Person“. Die automatische
Zuführung in den Pool folgt mit der Buchung des Einschulungsbonus; dafür fehlt noch der anzuwendende Satz (BP8).

**Stand 19.12.2026:** Umgesetzt sind das Pool-Konto je Firma mit Stand, Verlauf und Summen nach Art (Seite
„Provision“, Ansicht „Bonuspool“), manuelle Zuflüsse, Verwendungen und Korrekturen mit Grund sowie der Endstatus
„Keine berechtigte Person“ im Einschulungsvorgang (Firmenansicht seit 22.12.2026 nur im lokalen Testbetrieb). Eine
Verwendung über den Stand hinaus wird abgelehnt. Die automatische Zuführung des Einschulungsbonus fehlt weiterhin.

**Rückfragen an die Firma:** [Fragen an die Firma, Abschnitt „Bonuspool“](Fragen_an_die_Firma.md).

---

## A-14 — Karrierestufen und vorläufige Werte: Regeln fehlen

| | |
|---|---|
| **Bezug** | Pflichtenheft §5.1, §6, §10.1, §10.3, §10.4, §10.6; BR-01 bis BR-04, BR-10, BR-28; Test- und Änderungsliste vom 03.11.2026, Punkt 8 |
| **Datum** | 17.12.2026 |
| **Status** | mit Firma abzustimmen; mit Annahmen umgesetzt (19.12.2026) |
| **Change** | `add-career-levels-and-commission-ledger` (4T.1) |

**Was im Pflichtenheft geklärt ist:** Anzahl, Name, Reihenfolge, QP-Grenzen und Provisionsregeln der Stufen sind
einstellbar und zeitlich versionierbar. QP bestimmen die Stufe, PP die Provision. Der Satz hängt von der Stufe und dem
**Provisionsmodell des Artikels** ab, das getrennt von der Produktkategorie einstellbar ist (§5.1). Werte bleiben bis
zur Abrechnung vorläufig; maßgeblich ist das Bezahldatum, abgerechnet wird am 20. des Folgemonats.

**Was im Portal fehlt:** Das Provisionsmodell am Artikel (siehe A-04) und das Bezahldatum der Bestellung. Ohne
Bezahldatum und Abrechnungslauf lässt sich nicht automatisch feststellen, wann ein Wert nicht mehr vorläufig ist.

**Geplante Umsetzung (Annahmen bis zur Antwort der Firma):**

- QP zählen seit Beginn, und zwar aus abgeschlossenen Bestellungen und Korrekturen (K1, K3).
- Der Aufstieg erfolgt automatisch, einen Abstieg macht nur die Firma mit Grund (K2).
- Eine neue Stufe oder ein geänderter Satz gilt für Bestellungen, die danach gebucht werden (K4).
- Alle Partner starten auf der niedrigsten Stufe; Sätze trägt die Firma selbst ein (K5).
- Artikel ohne Provisionsmodell bringen PP und QP, aber keine Provision (K6).

**Was abweicht:**

- **Keine Regelversionen mit Gültig-ab-Datum (BR-04):** Jede Buchung speichert Stufe, Modell und Satz. Eine Änderung
  gilt ab dem Speichern für neue Buchungen; ein Datum in der Zukunft lässt sich nicht vorab hinterlegen.
- **Kein Abrechnungslauf (§10.6, BR-28):** Alle Werte bleiben „vorläufig“. Bezahldatum und Abrechnung folgen mit B-07.
- **Keine Bewegungen aus Storno und Retoure:** Bis 5T.2 bucht die Firma solche Fälle als Korrektur mit Grund.
- **Bestandsbestellungen:** Bestellungen vor der Umstellung behalten ihren gespeicherten Prozentwert und Betrag; sie
  werden nicht in PP umgerechnet und zählen nicht zu den QP.

**Rückfragen an die Firma:** [Fragen an die Firma, Abschnitt „Karrierestufen“](Fragen_an_die_Firma.md).

## A-15 — Eigenbestellung: abgeschlossen statt bezahlt und weitere Annahmen

| | |
|---|---|
| **Bezug** | Pflichtenheft §10.2; BR-25 bis BR-27; T-17 bis T-20; Test- und Änderungsliste vom 03.11.2026, Punkt 1; Besprechung vom 16.11.2026 |
| **Datum** | 19.12.2026 |
| **Status** | mit Firma abzustimmen; mit Annahmen umgesetzt |
| **Change** | `partner-internal-order` (4T.2) |

**Was im Pflichtenheft geklärt ist:** Bei einer Bestellung für den eigenen Bedarf erhält der Partner statt einer
Provision einen Eigenrabatt in Höhe des Satzes seiner Stufe für das Provisionsmodell des Artikels. Für Geräte gilt der
Rabatt erst ab 15.000 kumulierten PP aus bezahlten Eigenbestellungen, einschließlich eines erfassten Startwerts.

**Geplante Umsetzung (Annahmen bis zur Antwort der Firma):**

- Jeder Partner hat einen eigenen Endkunden „Eigenbedarf“, der aus seinen Stammdaten übernommen wird.
- Der Eigenrabatt folgt dem Verkaufsanteil der Stufe; die Firma kann je Stufe und Modell einen eigenen Satz eintragen.
- Die Schwelle ist je Provisionsmodell einstellbar und nicht fest an ein Modell gebunden.
- Der Rabatt wird vom Nettopreis abgezogen, kaufmännisch auf vier Nachkommastellen gerundet; der Bruttopreis wird daraus
  berechnet.
- Eigenbestellungen bringen keine Provision, auch wenn unter der Schwelle kein Rabatt gewährt wird.
- Die Firma kann eine Eigenbestellung im Namen des Partners erfassen (z. B. nach einem Anruf); gespeichert wird, wer
  sie erfasst hat. Über den Webshop sind Eigenbestellungen nicht möglich.
- PP und QP von Eigenbestellungen werden gebucht; die QP zählen für die Karrierestufe.

**Was abweicht:**

- **Abgeschlossen statt bezahlt:** Es gibt noch kein Bezahldatum (B-07). Für die kumulierten PP zählen daher
  abgeschlossene Eigenbestellungen.
- **Keine Minderung durch Widerruf oder Retoure:** Die kumulierten PP sinken erst mit 5T.2.
- **Erreichen der Schwelle:** Die Bestellung, mit der die Schwelle erreicht wird, bleibt ohne Rabatt; erst Bestellungen
  nach ihrem Abschluss werden rabattiert.

**Rückfragen an die Firma:** [Fragen an die Firma, Abschnitt „Eigenbestellung“](Fragen_an_die_Firma.md).

---

## A-16 — Gutscheine, Aktionen, Höchstmengen und Versandkostengrenze fehlen

| | |
|---|---|
| **Bezug** | Pflichtenheft §9 (Warenkorb, Aktionen und Gutscheine), §5.1 (maximale Warenkorbmenge), §7.2 (Gutscheincode im Bestellablauf) |
| **Datum** | 26.12.2026 |
| **Status** | mit Firma abzustimmen; nicht umgesetzt |
| **Change** | noch keiner |

**Vorgabe:** Das Pflichtenheft zählt Gutscheine und Aktionen zum aktuellen Umfang. Sie sind eigene Preisregeln und
gelten auch, wenn der Partner für den Kunden bestellt. Gutscheine senken den Kaufpreis, PP und QP bleiben gleich.
Aktionen können für ihren Zeitraum eigene Preise, PP und QP haben. Dazu kommen eine einstellbare Höchstmenge je Artikel
oder Kategorie und eine Versandkostengrenze.

**Was abweicht:**

1. **Keine Gutscheine und Aktionen:** Es gelten immer die Preise, PP und QP aus dem Artikelstamm, im Portal und im
   Webshop.
2. **Keine einstellbare Höchstmenge:** Es gilt eine feste Obergrenze von 10.000 Stück je Artikelzeile.
3. **Keine Versandkosten:** Das Portal berechnet keine, daher gibt es auch keine Grenze für versandkostenfreie
   Lieferung.

**Begründung:** Die Firma nannte am 03.11.2026 Double-Opt-in, Artikelstammdaten und Grundlagen der Provision als
vorrangig; diese Themen wurden zuerst umgesetzt. Gutscheine und Aktionen greifen in Preis, PP, QP und Provision ein und
brauchen vorher Entscheidungen der Firma, etwa zur Kombinierbarkeit. Laut Besprechung vom 22.12.2026 ist das Projekt für
die Diplomarbeit grundsätzlich fertig, Weiteres ist firmenspezifische Anpassung. Eine ausdrückliche Bestätigung, dass
Gutscheine und Aktionen nicht zur Diplomarbeit gehören, liegt nicht vor.

**Rückfragen an die Firma:** [Fragebogen](Fuer_Kunden/Quellen/Firmentermin_Fragebogen.md), Fragen 43 bis 45.
