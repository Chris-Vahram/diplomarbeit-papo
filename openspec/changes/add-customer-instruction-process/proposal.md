## Why

§§11.4–11.6 require a traceable customer instruction (Einschulung) after a relevant sale. Partner training history in 4C does not establish who actually instructed the customer. A seller and an instructor may differ.

## What Changes

- Identify each relevant service from the agreed order snapshot and track assignment, reassignment, delivery, proof and customer notification.
- Provide the confirmed instructor and service reference for a later commission integration. Monetary decisions remain with Tobias.
- Resolve Q8, P2 and the order contract before enabling production cases. No automatic payout, public icons, new checkout or loan workflow.

## Capabilities

### New Capabilities

- `customer-instruction`: order-linked instruction cases for the company and the assigned partner.

### Modified Capabilities

None in this proposal. The local order test uses the existing order capture and commission contracts. A production order-source contract and commission movements require coordination with Tobias.

## Impact

New tenant-scoped persistence, company and partner views, secured proof handling and the existing redirected mail infrastructure. Depends on 4C entitlement and an agreed order source. Separate from 4T.1 calculation and 4T.2 discount decisions.

## Pilot extension, 20.12.2026
Recheck eligibility before closure and provide a durable, correctable result to the internal
commission consumer. Payment checks and bookings remain outside this change.

## Change A – gespeicherte Testbestellungen, 21.12.2026

Interne Prüfung und ausdrückliche Fallanlage für gespeicherte Testpositionen. Die bestehenden
Bestellwege rufen diese Funktionen nicht auf. Kein Import alter Aufträge, keine Buchung oder Mail.

## Change A – lokaler Bestellanschluss, 22.12.2026

Chris hat die lokale automatische Fallanlage beim Erstellen einer Kundenbestellung über
Partnerportal, manuelle Firmenbestellung und Shop freigegeben. Sie ist auf ausdrücklich bestätigte
Test-Einzelartikel mit Menge eins begrenzt. Bei Eigenbedarf bleibt Nullrabatt ebenso wie ein
fehlender Rabatt ungeklärt, positiver Eigenrabatt ist ausgeschlossen. Der Testanschluss ist
standardmäßig aus und auf Entwicklungs- und Testbetrieb begrenzt. Der Verkäufer bleibt bevorzugt,
bei fehlender Berechtigung wählt das System automatisch den berechtigten Ersatzpartner mit den
wenigsten offenen Fällen aus dem lokalen Bestellanschluss (Gleichstand: niedrigste Partner-ID).
Die Firma kann die Zuteilung über den vorhandenen internen Vorgang ändern. Ohne berechtigte Person
bleibt der Fall offen. Chris erlaubt die dafür notwendigen lokalen Änderungen am gemeinsamen
Bestellcode von Tobias. Der produktive Herkunftsvertrag, Q8 und P2 warten weiterhin auf die
Abstimmung beziehungsweise Firmenfreigabe. B beginnt nach bestandener technischer A-Abnahme.

## Change B – Firmenverwaltung, 22.12.2026

Die Firma erhält die Ansicht „Einschulungen“ für Fälle aus lokalen Testbestellungen: Liste mit Filtern,
Falldetail, Zuteilen/Ersetzen mit optionalem Grund, erfolgloser Abschluss und einmalige Korrektur.
Nur in DEV/TEST. Eine neue nullable Spalte `instruction_assignment.reason`. Keine Bestätigung,
kein Nachweis, keine Mail und keine Bonusbuchung.

## Change C – Durchführung und Nachweis, 22.12.2026

Der zugeteilte Partner sieht seine Fälle aus lokalen Testbestellungen unter „Meine Einschulungen“, nimmt sie an,
trägt optional einen Termin ein und bestätigt die Durchführung per Onlineformular oder hochgeladenem
Papierformular. Die Firma sieht Annahme, Termin und Nachweis im Fall. Nur DEV/TEST. Neue Tabelle
`instruction_proof` und drei nullable Spalten an `instruction_assignment`. Keine Kundenmail, keine Bonusbuchung.

## Change D – Mails nach der Bestätigung, 22.12.2026

Nach einer bestätigten Einschulung erhalten Endkunde und Firma eine E-Mail, der Endkunde mit Bemerkung und
Papierformular. Korrigiert die Firma später, bekommt der Endkunde eine Korrekturmail. Die Firma sieht den Versandstatus
im Fall und kann erneut senden. Neue Tabelle `instruction_email`, zwei optionale Kontaktfelder im Firmenprofil. Kein
Link zur Gegenbestätigung, keine Bonusbuchung.
