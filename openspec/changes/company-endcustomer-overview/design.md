## Context

Endkunden (`Kunde`) gehören einem Partner (`ownerPartner`), der Partner gehört einer Firma (`Partner.company`, seit `add-company-tenancy`). Heute gibt es nur partnerseitige Endpunkte (`KundeResource`, `/api/partner/customers`); der Kommentar dort hält fest, dass die Firma Endkunden nur über das Bestelldetail sieht. Diese Entscheidung wird mit diesem Change bewusst geändert (Test- und Änderungsliste Punkt 4, Pflichtenheft §4).

Vorhandene Bausteine:
- `KundeService.update(partner, id, request)`: Validierung (`validatePortal`), Stammdaten (`applyMasterData`), DOI-Neustart bei geänderter E-Mail (`doiService.restart`), Sperre bei `ABGELAUFEN`.
- `KundeService.listForPartner` mit einer Abfrage inklusive letztem Bestelldatum.
- `KundeDto` mit DOI-Feldern, `missingFields`, `displayName`.
- `CustomerAuthorization` mit einfachen IDs (`kundeId`, `partnerId`, `companyId`) und Textversionen.
- `CurrentCompany` löst die Firma ausschließlich aus dem verifizierten Login auf.
- Frontend: `customer-dialog.js` (Anlage/Bearbeitung, Endpunkt fest `/partner/customers`), `lib/doi.js` (Badge, Sortierung), `lib/origin.js` (Herkunft), `data-table` mit `searchKeys` und `filters`, Muster `company-order-list-page.js` (Liste + Detail-Modal).

Fachliche Grundlage: Erkundung mit Tobias am 15.12.2026; Vorschläge 1–8 übernommen.

## Goals / Non-Goals

**Goals:**
- Firma sieht, sucht und filtert alle Endkunden ihrer Partner, mit DOI-Status und Partnerzuordnung.
- Firma korrigiert Portal-Endkunden mit denselben Regeln wie der Partner; keine zweite Validierungslogik.
- Strikte Firmentrennung serverseitig.
- Nachvollziehbar, ob zuletzt Firma oder Partner geändert hat.

**Non-Goals:**
- Endkunden einem anderen Partner zuteilen (A-11).
- Endkunden durch die Firma anlegen oder löschen.
- Vollständiges Änderungsprotokoll mit Feldwerten; Protokoll abgewiesener Zugriffe (A-11).
- Bearbeitung von Shop-Endkunden durch die Firma.
- Serverseitige Paginierung.
- Export der Endkunden (Aufgabe 3C, Chris).

## Decisions

### D1 — Eigene Firmen-Resource, gemeinsame Service-Logik
`CompanyCustomerResource` unter `/api/company/customers` (`@RolesAllowed("company")`) mit `GET`, `GET /{id}`, `PUT /{id}`. `KundeService` bekommt `listForCompany(company)`, `detailForCompany(company, id)`, `updateForCompany(company, id, request, subject)`. Die bestehende Update-Logik wird in eine private Methode `applyUpdate(kunde, request, role, subject)` gezogen, die Partner- und Firmenweg gemeinsam nutzen.
*Alternative:* Partner-Endpunkt für die Rolle `company` öffnen — verworfen, weil `CurrentPartner` dort den Besitz prüft und die Rollen sauber getrennt bleiben sollen (bestehendes Muster `/api/company/...`).

### D2 — Firmentrennung über den Besitzer
`findForCompanyOrThrow(company, id)` lädt `Kunde k where k.id = :id and k.ownerPartner.company = :company`; kein Treffer → 404 „Kunde nicht gefunden.“ (gleicher Text wie beim Partner, keine Auskunft über fremde IDs). Die Liste nutzt dieselbe Abfrage wie `listForPartner`, mit `k.ownerPartner.company = :company` und `join fetch` auf den Partner, damit keine N+1-Abfragen entstehen.

### D3 — DTOs
- Liste: neues `CompanyKundeDto` = Felder aus `KundeDto` plus `partnerId`, `partnerName`, `partnerNumber`, `partnerActive`. Umsetzung als Record mit eingebettetem `KundeDto` (`customer`) und Partnerfeldern, damit `KundeDto` unverändert bleibt.
- Detail: `CompanyKundeDetailDto` = `CompanyKundeDto` plus `authorization` (Zeitpunkt, Textversionen; `null` bei Bestand/Shop), `orders` (id, Datum, Status, Bruttosumme `orderValue`, neueste zuerst) und `lastChange` (Zeitpunkt, Rolle). Das Login-Subjekt wird nur der Firma geliefert.

### D4 — Letzte Änderung als drei Spalten am Kunden
`Kunde.lastChangedAt` (Instant), `lastChangedByRole` (Enum `COMPANY`/`PARTNER`, String), `lastChangedBySubject` (String, 64). Nullable, Hibernate `update` legt sie an, keine Migration. Gesetzt nur in `applyUpdate`. `KundeDto` erhält `lastChangedAt` und `lastChangedByRole` (ohne Subjekt), damit der Partner-Dialog den Hinweis zeigen kann.
*Alternative:* Eigene Tabelle `CustomerChangeLog` mit Feldwerten — verworfen: §4 nennt Protokolle, die Mail verlangt nur Bearbeiten; ein volles Protokoll braucht Regeln zu Aufbewahrung und Personendaten (Abweichung A-11, Rückfrage an die Firma).

### D5 — Shop-Endkunden nur lesbar, abgelaufene gesperrt
`updateForCompany` wirft 409 „Shop-Endkunden pflegen ihre Daten selbst.“ für `origin == SHOP` und übernimmt die bestehende 409-Sperre für `ABGELAUFEN`. Der Partner darf Shop-Endkunden weiterhin bearbeiten (bestehendes Verhalten, nicht Teil dieses Changes).

### D6 — Besitzer nicht änderbar
`KundeRequest` hat kein Partnerfeld; zusätzliche JSON-Felder werden ignoriert. Damit ist „Umhängen“ technisch ausgeschlossen, ohne eigene Prüfung.

### D7 — DOI-Neustart unverändert wiederverwenden
`doiService.restart(kunde)` bleibt die einzige Stelle. Die DOI-Mail nennt weiterhin den Besitzer-Partner, die Partnerinfo geht an ihn. So erfährt der Partner auch ohne eigene Mail, dass die Firma die E-Mail geändert hat.

### D8 — Frontend
- Neue Seite `company-customer-list-page.js` nach dem Muster der Bestellliste: `data-table` mit `searchKeys` (Name, Firmenname, Vor-/Nachname, E-Mail, Ort) und Filtern Partner, DOI-Status (inkl. „ohne DOI“ für Shop), Herkunft; Detail im Modal.
- `customer-dialog.js` erhält ein Attribut `endpoint` (Standard `/partner/customers`). Beim Bearbeiten werden die Einwilligungs-Checkboxen bereits nicht verlangt; für die Firma wird zusätzlich der Partner als nur lesbare Zeile gezeigt. Der Hinweis „Zuletzt von der Firma geändert am …“ erscheint im Partner-Dialog, wenn `lastChangedByRole == COMPANY`.
- Route `/company/customers` (Icon `contact`), Navigation nach „Partnerverwaltung“.

### D9 — Clientseitige Suche, keine Paginierung
Bei rund 100 Partnern bleibt die Liste klein genug; dasselbe Vorgehen wie bei Bestellungen und Partnern. Wird sie zu groß, folgt Paginierung in einem eigenen Change.

## Risks / Trade-offs

- [Firma und Partner bearbeiten gleichzeitig] → Letzter Speichervorgang gewinnt, wie heute zwischen zwei Partner-Sitzungen. Die Angabe „zuletzt geändert“ macht es sichtbar. Optimistisches Locking wäre ein eigener Change.
- [Firma ändert E-Mail, Endkunde wird unerwartet gesperrt] → Hinweis im Dialog wie beim Partner („Eine neue Bestätigungsmail wird gesendet, bis dahin keine Bestellung möglich.“); Partner bekommt die Partnerinfo.
- [Login-Subjekt ist eine technische ID] → Für die Firma reicht in der Anzeige die Rolle; das Subjekt dient nur der Nachvollziehbarkeit in der Datenbank.
- [Kommentar in `KundeResource` widerspricht neuem Verhalten] → Kommentar beim Umbau anpassen.

## Migration Plan

Drei neue nullable Spalten über Hibernate `update` (demo/prod) bzw. drop-and-create (dev/test). Bestandskunden zeigen „keine Angabe“. Kein Datenumbau, kein Rollback-Schritt nötig; ein Revert lässt die Spalten ungenutzt zurück.

## Open Questions

Rückfragen an die Firma stehen in `Documentation/Abweichungen_Pflichtenheft.md`, A-11:
1. Soll die Firma Endkunden einem anderen Partner zuteilen können, und was gilt dann für bestehende Bestellungen und Provisionen?
2. Reicht „zuletzt geändert von Firma/Partner am …“, oder wird ein vollständiges Änderungsprotokoll mit alten und neuen Werten gebraucht?
3. Sollen abgewiesene Zugriffe von Partnern auf fremde Endkunden protokolliert werden, und wer wertet das aus?
4. Soll die Firma Endkunden löschen können?
