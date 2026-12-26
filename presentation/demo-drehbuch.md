# Demo-Drehbuch für den Probe-Gallopp

## Demo-Unternehmen

Die Vorführung spielt bei der erfundenen **Alpenwerk Handels GmbH**, einem Händler für Werkzeug und Baubedarf.

| Rolle | Wer | Login |
|---|---|---|
| Unternehmen | Alpenwerk Handels GmbH | `company-demo` |
| Partner | Huemer GmbH, Linz | `partner-demo` |
| Endkunde | ein vorbereiteter Demo-Endkunde | kein Portal-Login |

Einstiegssatz: „Alpenwerk verkauft Werkzeug nicht direkt, sondern über Partner. Einer davon ist die Huemer GmbH in Linz.“

Der Name steht in den Demo-Daten der **lokalen** Umgebung ([SETUP](../docs/SETUP.md)). Ein neu gestartetes
Dev-Backend legt die Demo-Daten frisch an. Die öffentliche VM hat eigene Daten und zeigt diesen Namen nicht.

## Vorbereitung

- Mit den synthetischen Demo-Konten `company-demo` und `partner-demo` arbeiten, beide Logins vorher einmal prüfen.
- Für neue Datensätze den Namenszusatz „Demo“ verwenden.
- Einen freigeschalteten Artikel und einen bereits per E-Mail bestätigten Portal-Endkunden mit vollständiger Adresse bereithalten.
- Die Demo-Erklärung folgt der Rollenstruktur: Unternehmen → Partner → Endkunde.

## 1. Artikel im Company-Bereich

1. Als Company anmelden und **Artikel** öffnen.
2. **Neuen Artikel anlegen** auswählen und einen temporären Artikel „Demo-Artikel“ mit eindeutiger Artikelnummer, Nettopreis AT und Steuersatz speichern.
3. Den Artikel öffnen, Namen oder Preis ändern und die Änderung speichern.
4. Den temporären Artikel löschen.

Satz dazu: „Das Unternehmen verwaltet Artikel und legt fest, welche Artikel ein Partner bestellen darf.“

## 2. Partner verwalten

1. **Partnerverwaltung** öffnen und einen temporären Partner „Demo Partner“ anlegen.
2. Den Partner bearbeiten, zum Beispiel den Namen ändern, und speichern.
3. Den temporären Partner wieder löschen.

Satz dazu: „Das Unternehmen verwaltet Partner und sieht alle Bestellungen. Der Partner erhält einen gemeinsamen organisatorischen Zugang für seine Firma.“

## 3. Endkunden anlegen und verwalten

1. Als Partner anmelden und **Endkunden** öffnen.
2. **Neuen Endkunden anlegen** auswählen.
3. Kundentyp, Anrede, Vor- und Nachname, E-Mail, Telefon, Rechnungsadresse mit Land und Sprache eintragen. Bei Firmen auch den Firmennamen angeben.
4. Die vier Zustimmungen im Demoablauf erläutern, bestätigen und speichern. In der Liste den offenen Status zeigen. Erst nach Klick auf den Bestätigungslink in der E-Mail ist eine Bestellung möglich.

Satz dazu: „Der Partner legt Endkunden an und verwaltet sie. Der Endkunde braucht keinen Portalzugang; im Webshop kann er selbst bestellen.“

## 4. Bestellung für den Endkunden simulieren

1. **Neue Bestellung** öffnen.
2. Den vorbereiteten, bereits bestätigten Endkunden suchen und auswählen.
3. Einen oder mehrere freigeschaltete **Artikel** mit Mengen in die Bestellung aufnehmen.
4. Die Zusammenfassung zeigen: Endkunde, Artikel, Mengen, Gesamtwert und Provision.
5. Den Hinweis „Bitte Bestellung überprüfen und kostenpflichtig aufgeben“ vorlesen.
6. Die drei Pflichtbestätigungen zu Adresse, Widerruf und AGB erläutern und im Demoablauf setzen. Bestellung absenden und Bestellnummer zeigen.

Satz dazu: „Der Partner führt die Bestellung für den Endkunden durch. Der Endkunde bezahlt dem Unternehmen und erhält Ware und Bestätigung.“

## 5. Rollen und Statuswechsel

- **Unternehmen:** verwaltet Partner und Artikel, schaltet Artikel frei, sieht alle Bestellungen und ändert deren Status.
- **Partner:** sieht eigene Endkunden, eigene Bestellungen und freigeschaltete Artikel. Die Bestellung wird automatisch dem Partner zugeordnet.
- **Endkunde:** nutzt das Portal nicht direkt, sondern bestellt über den Partner oder im Webshop.
- **Status:** Das Unternehmen führt eine Bestellung von **Eingereicht** über **Geprüft** zu **Abgeschlossen**.
- **Provision:** Berechnet wird sie aus den PP des Artikels und dem Satz der Karrierestufe. Alle Beträge sind vorläufig.

## 6. Neue Funktionen seit dem Protokollstand 14.09. zeigen (optional, 2 Minuten)

Nur vorbereitete synthetische Demo-Daten verwenden; keine echten Steuerkennungen
oder vertraulichen Nachweise im Unterricht zeigen. Die folgenden Schritte vor
dem Vortrag einmal selbst durchgehen; diese Anleitung ersetzt keine Abnahme.

1. Als Unternehmen das Firmenprofil mit Steuer- und Registerkennung zeigen.
2. Bei einem Demo-Partner die interne Notiz zeigen. Beim Wechsel zur Partnerrolle
   erklären, dass diese Notiz nicht im Partnerbereich ausgegeben wird.
3. Einen vorbereiteten Partnernachweis im Partnerprofil zeigen; anschließend in der
   Firmenansicht Prüfstatus und Annahme/Ablehnung erläutern. Ein Ersatz setzt die
   Prüfung zurück; Annahme aktiviert den Partner nicht automatisch.
4. Beim Hosting keine neue Live-Störung provozieren. Die belegten Health-/Rollback-
   Prüfungen anhand der Folie erklären; ein Rollback stellt keine DB-Daten zurück.

Satz dazu: „Diese Stammdaten und Nachweise sind umgesetzt. Zahlungserfassung
und Teamprovision sind dagegen erst als Ausbau geplant.“

## 7. „Mein Webshop“ zeigen (Feedback 16.11.)

1. Als Partner **Mein Webshop** öffnen.
2. Einstieg mit dem Satz: „Hier gestalten Sie Ihren Shop für Ihre Endkunden.“
3. **Shop bearbeiten** öffnen, einen Abschnitt zeigen und den Design-Assistenten erklären.
4. Status und Freigabe erklären: „Die Freigabe und Freischaltung des Shops erfolgt durch den
   Distributor.“

Begriff: Das Unternehmen heißt in der Demo **Distributor** (es will Vertriebspartner haben),
nicht „Lizenzgeber“.

## Abschluss

Kurz zusammenfassen: „Der bisher manuelle Ablauf per E-Mail oder Telefon wird zu einer nachvollziehbaren Struktur: Das Unternehmen verwaltet die Stammdaten, der Partner bestellt für seinen Endkunden.“
