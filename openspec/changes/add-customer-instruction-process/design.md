## Context

At db21be9 OrderItem snapshots PP, QP and product group but lacks Fachbereich and instruction requirement. CommissionRecord has one order and one recipient. Neither current article state nor a commission row identifies an instruction service.

## Goals / Non-Goals

Trace one service from trigger to confirmation. Keep settlement, rates, PP/QP calculations, checkout and public icons outside this change. Follow A-12 and [the questions](../../../Documentation/Fragen_an_die_Firma.md).

## Decisions

1. Agree the boundary with Tobias first. Input per service needs company, order, position, component if applicable, stable service key, seller, Fachbereich, instruction requirement and applicable own-discount exclusion. Resolve these server-side from historical data. Use fixtures until the order producer exists. Never infer historical flags from today's catalog.
2. Enforce uniqueness per company and agreed service key in PostgreSQL. Reassignment changes the assignee on the same case. Record actor, timestamps and transitions. Use transactional version checks so an old form cannot confirm after reassignment. Company resolves through CurrentCompany, partner through CurrentPartner. Limit customer details to what the assigned instructor needs.
3. Model §11.5 as OFFEN → ZUTEILUNG_ERFORDERLICH or ZUGETEILT → ANGENOMMEN/TERMINIERT → DURCHGEFUEHRT → NACHWEIS_VORHANDEN → AUSZAHLUNGSRELEVANT. Resolve the meaning of the slash, permitted transitions and reassignment cutoff before implementation. Final status represents a handoff, never payment.
4. Save the instructor confirmation and proof reference together. Online form or protected paper upload. Reuse upload validation without sharing trade-proof storage. Schedule the customer email after commit using a durable deduplication key per confirmation. Retry failed delivery without repeating confirmation. Optional customer acknowledgement cannot block handoff.
5. Proposed output for Tobias: company, service key, order/position/component references, performing partner, confirmation instant and proof status. No proof file or customer contact in commission data. The consumer deduplicates by company and service. 4T.1 owns booking, payment checks and reversal. No final credit from assignment alone.

## Risks / Trade-offs

Duplicate delivery, stale forms and late returns can create wrong recipients. Test retries, reassignment races and corrections end to end before connecting real movements. A cancelled order must not silently retain a new bonus. Agree the correction path with Tobias first.

## Migration Plan

Add isolated tables via Hibernate. No automatic historical backfill. Rehearse main → new → main → new on local PostgreSQL with preserved cases. Quiesce mail and movement consumers before rollback to avoid repeated external effects.

## Open Questions

- Q8: order event, service unit for quantity and sets, and overlap with a prior loan. Which historical orders, if any?
- P2: who selects a replacement, when to recheck entitlement, how to handle loss of eligibility and changes after confirmation?
- P3: who owns cancellation and correction events after confirmation or settlement? How are delayed confirmations handled?
- Agree proof fields, file limits, retention, access after reassignment, email recipient and text. Customer confirmation link remains optional.
- Confirm the producer and consumer with Tobias. The complete integration depends on 4T.1 and the applicable 4T.2 exclusion. Fixture-based development does not.
- P4: shared partner accounts identify a business. Agree how to identify the actual instructor before accepting confirmation. Include the agreed evidence reference in the handoff if required. Never infer a named individual from a shared login.

## Pilot scope agreed with Chris on 18.12.2026

Use synthetic orders with one unit of a standalone article. The company assigns a replacement.
Verify authorization, stale confirmations and idempotent handoff with fixtures. Actual orders, sets
and larger quantities require a confirmed producer and trigger. Individual confirmation, identity
evidence and live processing remain subject to company approval. Prepare payment and correction
scenarios with Tobias using test data and leave real bonus posting out of the pilot.

## Local implementation boundary

The synthetic order service is internal. It accepts known facts for one standalone unit and
uses company, order reference and position reference as a provisional unique key. No order table
or shop integration is assumed. The existing company row lock serializes case creation,
replacement and confirmation with catalog and ownership changes. The assigned partner is
locked while entitlement is checked. Each assignment is stored separately with its actor and time.
The revision rejects stale requests. For the pilot any replacement after confirmation is
rejected until the correction rules are decided.

A synthetic confirmation must contain a synthetic personal identity and proof reference.
The confirmation and assignment check share one transaction. Repeating exactly the same
confirmation at the original revision returns the same handoff. Conflicting repeats fail.
The handoff exposes company, provisional service key, order and position references, performing
partner, confirmation time and proof status. It contains no customer details or proof reference.
No REST resource, production OrderService caller, actual proof upload, notification or commission
consumer is connected. Live identity and correction rules remain open.

## Pilot decision, 20.12.2026

Chris requires a fresh check for every new unsuccessful closure. Under the company lock,
lock candidates with unended ownership in partner ID order before checking their current training.
Unavailability alone cannot justify closure. Keep the existing terminal row and version.
Nullable correction fields retain both facts across restarts without a second payout path.
The internal reader returns the original together with any correction. The consumer must
deduplicate by company, service key and event kind in its booking transaction and suppress
new bookings on corrected results. No live consumer, payment or pool rule is authorized.

## A – Bestellanbindung, Plan vom 21.12.2026

**Nur Planung.** Der interne Pilot bleibt unverändert. Keine Aktivierung im Bestellablauf.

1. Gespeicherte Testposition ausschließlich über Firma, Auftrag und Position gemeinsam lesen.
   Verkäufer aus dem Auftrag beziehen. Die Werte von OrderItem beim Kauf verwenden
   (Fachbereich, requiresInstructionSnapshot, Menge, ownDiscountPercent) sowie Order.purpose.
   Spätere Änderungen am Artikel dürfen das Ergebnis nicht beeinflussen.
2. Zuerst lesend zwischen relevant, ausgeschlossen und ungeklärt unterscheiden.
   Nur eindeutig belegte Einzelartikel mit Menge eins prüfen. Kein Rückschluss von Menge eins
   auf einen Einzelartikel, solange die Kennzeichnung für Sets fehlt. Explizites Nein und
   rabattierter Eigenkauf sind ausgeschlossen. Fehlende Pflichtangaben niemals als Nein werten.
   Bei Kundenaufträgen ist ein leerer Eigenrabatt normal. Bei Eigenbedarf müssen Nullrabatt
   und unbekannter Rabatt unterscheidbar bleiben. Freigabe für Nullrabatt offen.
3. Vor dem ersten Schreibzugriff mit Tobias die Herkunft der Leistungskennung festlegen.
   Synthetische Referenzen können dieselben Nummern haben wie Aufträge. Ein erneuter Versuch
   darf weder eine Pilotbestätigung übernehmen noch einen zweiten echten Fall erzeugen.
   Datenbank-Eindeutigkeit, Migration und Rollback getrennt prüfen.
4. Erst nach Freigabe von Q8 den Auslöser, die zugelassenen Bestellwege und Wiederholungen
   mit Tobias anbinden. P2 vor der automatischen Zuteilung klären. Keine rückwirkende Anlage
   ohne Entscheidung. Firmenverwaltung (B), Partnernachweis (C), Mail (D) und Buchungen
   separat testen und veröffentlichen.

**Prüffälle für A.** Falsche Firma oder fremde Position, geänderter Artikel, fehlender
Fachbereich, offene Einschulungspflicht, rabattierter Eigenkauf, Nullrabatt, Altbestand,
Menge zwei, Set, gleich nummerierter Pilotfall und zwei gleichzeitige Auftragsmeldungen.
Der lesende Schritt darf weder Fälle noch Mails oder Buchungen auslösen.

### Freigabe für den internen Test am 21.12.2026

Chris hat die Prüfung und Fallanlage im Test freigegeben. Die aufrufende Testumgebung muss
den Einzelartikel ausdrücklich bestätigen. Menge eins allein reicht nicht. Bei Eigenbedarf
bleibt ein Nullrabatt ebenso wie ein fehlender Rabatt ungeklärt. Ein positiver Eigenrabatt
oder eine ausdrücklich verneinte Einschulungspflicht schließt den Fall aus.

Die Testposition wird über Firma des Verkäufers, Auftrag und Position gemeinsam gelesen.
Der synthetische Pilot akzeptiert ausschließlich positive Referenzen. Gespeicherte Testfälle
verwenden deshalb intern die negierte Auftragsnummer im bestehenden Eindeutigkeitsschlüssel.
Nach außen bleiben die Nummern positiv und der Leistungsschlüssel lautet
`stored-test:<Auftrag>:<Position>`. Die bestehende Firmensperre serialisiert die Anlage.
Keine Schemaänderung. Vor einer produktiven Nutzung müssen Tobias und Chris eine dauerhafte
Herkunftskennzeichnung und die Verarbeitung bestehender Daten vereinbaren. Keine Freigabe
für den produktiven Auslöser, Mengen über eins oder Sets.

### Abgrenzung von technischer Anbindung und Produktivbetrieb

Vor Beginn von B soll der echte Bestellweg mit Testdaten bis zur Fallanlage geprüft sein.
Dazu müssen Auslöser, Bestellwege und Kennung vereinbart sein. Ein fehlgeschlagener Auftrag
darf keinen verwaisten Fall hinterlassen. Die technische Abnahme erteilt keine Betriebsfreigabe.
Die Aktivierung erst mit B ist eine Empfehlung, damit die Firma offene Fälle bearbeiten kann.

### Technischer Anschluss für die lokale Abnahme — Planreview 21.12.2026

**Vorschlag zur Entscheidung durch Chris.** Tobias hat in D12 des Changes
`add-career-levels-and-commission-ledger` die Bestellerstellung als Datenquelle vorgeschlagen.
Der zu prüfende lokale Anschluss umfasst Partnerportal, manuelle Firmenbestellung und Shop,
sofern Chris diese Wege bestätigt. Die Firma muss Q8 und P2 für den Echtbetrieb noch beantworten.
Die offene Auswahl betrifft auch das Setmerkmal und Eigenbestellungen ohne Rabatt.

1. Standardmäßig deaktivierter, ausschließlich lokal nutzbarer Testanschluss. Eine explizite
   serverseitige Liste bestätigter Test-Einzelartikel (Firma und Artikel-ID) begrenzt die Anlage.
   Weder Artikelname noch Menge allein beweisen die Einstufung. Nach Datenbank-Neuanlage muss
   die Liste erneut mit den Testdaten abgeglichen werden. Ohne bestätigte Einstufung, vollständige
   Momentaufnahme und Menge eins bleibt die Position ungeklärt. Altaufträge werden nicht nachgetragen.
2. Der gemeinsame Auslöser liegt nach `order.persist()` in `OrderService.createOrder`, in derselben
   Transaktion wie Bestellpositionen, Verkaufsbewegungen, Bestätigung und Bestellmail-Aufträge.
   Bei einem Fehler rollen auch Fall und Zuteilungshistorie zurück. Für den eingeschalteten Pilot
   zuerst Firma, dann Verkäufer sperren, bevor Fremdschlüssel geschrieben werden. Beim Shop muss
   das bereits vor der Kundenanlage und dem Zugriff auf den Bestell-Wiederholungsschlüssel erfolgen.
   Der Planreview identifizierte andernfalls mögliche PostgreSQL-Sperrkonflikte beim Hochstufen
   gleichzeitig gehaltener Sperren.
3. Für die isolierte Abnahme bleibt der vorhandene Datenbankschlüssel erhalten. Die drei Quellen
   werden durch die Vorzeichen der internen Auftrags- und Positionsreferenz unterschieden:
   synthetisch (+,+), gespeicherter Test (-,+), echter Bestellpfad mit Testdaten (+,-).
   Die nach außen gelieferten Referenzen sind positiv; die dritte Quelle erhält `order-test:`.
   Der Eindeutigkeitsschlüssel bleibt (Firma, Auftragsreferenz, Positionsreferenz).
   Vor Echtbetrieb sind eine dauerhafte Herkunftskennzeichnung und Datenmigration abzustimmen.
4. Die bisherige Berechtigungsprüfung bleibt Grundlage. Nach Sperrerwerb bereits geladene
   Partner aktualisieren, anschließend prüfen. Berechtigter Verkäufer wird zugeteilt, andernfalls
   entsteht ein Fall zur manuellen Zuteilung durch die Firma, sofern Chris P2 bestätigt.
   Bei Ersatz und Bestätigung wird erneut geprüft. Wiederholung verändert die bestehende Zuteilung
   oder Bestätigung nicht.
5. Abnahme durch echte Bestellaufrufe der bestätigten Wege mit Testdaten, inklusive eindeutiger
   Herkunft trotz gleicher Referenzen, paralleler Bestellungen und Wiederholungen derselben Leistung,
   expliziter Ausschlüsse, unvollständiger Positionen, Berechtigungsverlust, Ersatz, fremder Firma
   und erzwungenem Rollback nach der Fallanlage. Beim Shop auch den doppelten Checkout-Schlüssel
   prüfen. Zwei verschiedene Aufträge erzeugen zwei Leistungen; der Wiederholungsschutz je Leistung
   ersetzt keine allgemeine Deduplizierung neuer interner Aufträge.

Nach den gezielten Prüfungen folgen unabhängiger Diff-Review, vollständiger Backend-Paketbuild,
strikte OpenSpec-Prüfung und Aktualisierung der Übergabe. Change B beginnt erst nach bestandener
Abnahme des lokalen Anschlusses. Die produktive Aktivierung bleibt gesondert offen.

### Bestätigte lokale Entscheidungen vom 22.12.2026

Chris hat den Anschluss bei Bestellerstellung an allen drei Bestellwegen für lokale Testdaten
freigegeben. Nur ausdrücklich bestätigte Einzelartikel mit Menge eins sind zugelassen.
Nullrabatt und fehlender Rabatt bei Eigenbedarf bleiben ungeklärt, positive Eigenrabatte sind
ausgeschlossen. Der berechtigte Verkäufer erhält Vorrang. Falls er unberechtigt ist, sucht das
System automatisch den berechtigten Ersatzpartner mit den wenigsten offenen Fällen aus dem lokalen
Bestellanschluss. Bei Gleichstand entscheidet die niedrigste Partner-ID. Die Firma kann die
Zuteilung später über den vorhandenen Vorgang ändern. Ohne berechtigte Person bleibt der Fall in
`ZUTEILUNG_ERFORDERLICH`.
Chris hat die minimalen lokalen Änderungen an Tobias' gemeinsamem Bestellcode erlaubt.
Diese Freigabe gilt für die technische A-Abnahme. Q8, P2 und die dauerhafte Herkunftskennung
für produktive Fälle bleiben zu vereinbaren, einschließlich Behandlung alter Aufträge, Sets,
mehrerer Geräte, Nullrabatt und verbindlicher Ersatzregeln.

#### Lokale Umsetzung

1. Eine standardmäßig leere, serverseitig konfigurierte Liste bestätigter Test-Einzelartikel
   enthält Firma und Artikel-ID. Die Automatik ist ausschließlich bei Quarkus-Entwicklungs- oder
   Testbetrieb nutzbar und bleibt bei normalem gepacktem Betrieb auch mit gesetzter Liste aus.
   Aus der Liste folgt ausschließlich der lokale Nachweis des Einzelartikels. Die neue
   Bestellposition liefert Fachbereich, Einschulungspflicht, Menge und Eigenrabatt aus der
   gespeicherten Momentaufnahme. Auftragszweck, Verkäufer und Firma stammen vom Auftrag.
   Kein Clientparameter bewirkt Fallanlage oder Auswahl der Firma. Ausschlüsse und ungeklärte
   Positionen werden ohne Fall übersprungen; eine gemischte Bestellung kann relevante und nicht
   relevante Positionen enthalten.
2. `OrderResource` und `CompanyOrderResource` führen zur bestehenden Transaktion
   `OrderService.createForPartner` und weiter nach `createOrder`. `PublicShopResource` und
   `ShopCustomerResource` führen über `ShopOrderService.submit` zum selben Bestellkern.
   Bei aktivem Testanschluss sperrt der Bestellkern zuerst die Firma und den Verkäufer vor dem
   ersten Schreibzugriff (`legalTextArchive.storeCurrent`). Im Shop erfolgt die Sperre bereits
   in `ShopOrderService.create`, vor dem Löschen alter Wiederholungsschlüssel und der Kundenanlage.
   Nach `order.persist()` wird für die relevanten Positionen der interne Einschulungsvorgang
   in derselben Transaktion aufgerufen, einschließlich Fall und Zuteilungshistorie. Eine
   nachfolgende Ausnahme rollt die gesamte Bestellung einschließlich Fall zurück. Alle normalen
   Folgeoperationen bleiben erhalten, insbesondere SALE-Bewegungen, Bestellbestätigung und
   bestehende Bestellmail-Aufträge. Kein neuer Aufruf bei Statusänderung oder beim Start.
3. Die interne Kennung für den angeschlossenen Testpfad ist (+Auftrag, -Position), nach außen
   `order-test:<Auftrag>:<Position>` und positive Referenzen. Beide bisherigen Quellen bleiben
   erhalten. Auch die Handoff-Ergebnisse für erfolgreiche Bestätigung und erfolglosen Abschluss
   liefern positive Referenzen. Eine identische Wiederholung liefert den bestehenden Fall
   samt aktuellem Zustand, ohne Zuteilung, Bestätigung oder Abschluss neu anzulegen. Die
   bestehende Firmensperre und der Datenbank-Eindeutigkeitsschlüssel sichern dies ab.
4. Die Prüfung `PartnerTrainingService.eligibleForInstruction` bleibt maßgeblich. Wenn der
   Verkäufer nicht berechtigt ist, werden nur Kandidaten derselben Firma mit unendetem Warenbesitz
   im Fachbereich ermittelt; tatsächliche Berechtigung unter Sperre prüfen. Grundschulung
   und qualifizierender Warenbesitz sind erforderlich, eine aktuelle Wiederholung ist nach
   bestehender 4C-Regel keine zusätzliche Voraussetzung. Kandidaten werden in Partner-ID-Reihenfolge
   gesperrt und geladene Partner danach aktualisiert. Die Sperrreihenfolge bleibt vom Ranking
   unabhängig. Anschließend wird die Last aller berechtigten Ersatzpartner in einer gruppierten
   Abfrage je Firma und zugeteiltem Partner bestimmt. Gezählt werden ausschließlich offene Fälle
   (`ZUGETEILT`) der dritten Herkunft (positive Auftrags- und negative Positionsreferenz), über
   alle Fachbereiche des Partners. Ein Partner ohne solche Fälle hat Last null. Die niedrigste
   Last gewinnt, bei Gleichstand die niedrigste ID. Synthetische und gespeicherte Testfälle,
   abgeschlossene, bestätigte und unzugeteilte Fälle zählen nicht. Der berechtigte Verkäufer
   hat unabhängig von seiner Last Vorrang. Die automatische Zuteilung verwendet die bestehende
   Fall- und Historienlogik. Eine spätere Änderung durch die Firma und die synthetische
   Bestätigung prüfen die aktuelle Berechtigung und Revision erneut. Ein unberechtigter Verkäufer
   mit berechtigtem Ersatz behält seine bestehenden Verkaufsbewegungen, ein Einschulungsbonus
   oder automatischer erfolgloser Abschluss entsteht in A nicht.

Alle Testdaten bleiben lokal. Keine Schemaänderung vorgesehen. Die bestehende Pilotkennung mit
positiven internen Referenzen kann die spätere produktive Herkunftskennzeichnung nicht ersetzen.
Eine spätere Migration betrifft alle drei Testquellen und wird im produktiven Herkunftsvertrag
geregelt. Andere Testquellen behalten ihre bisherige automatische Verkäufer- und manuelle
Ersatzzuteilung, soweit für sie keine gesonderte Änderung beschlossen wurde.

#### Abnahmematrix für 5.5

Die Prüfungen verwenden PostgreSQL und die vorhandenen Quarkus-Testkonventionen. Die bestehenden
Tests `CustomerInstructionServiceTest`, `OrderResourceTest`, `ShopOrderResourceTest`, `OwnOrderTest`,
`OrderLineSnapshotTest` und Tests für Bestellbestätigung, Mail und Berechtigung bilden die Grundlage.
Neue Prüfungen müssen die automatische Anlage über die eigentlichen Bestellaufrufe und die
persistierten Fälle nachweisen. Die Abnahmekriterien gelten auch für eine Bestellung mit mehreren
unterschiedlichen Positionen.

| Prüfbereich | Erwartetes Ergebnis |
| --- | --- |
| Deaktivierte Automatik und normaler gepackter Betrieb | Bestellungen bleiben möglich, auch eine gesetzte Bestätigungsliste kann im normalen Betrieb keine Fälle auslösen. |
| Partnerportal, manuelle Firmenbestellung, Shop (Gast und Kontokundenpfad) | Eine relevante neue Kundenposition ergibt genau einen Fall mit korrektem Verkäufer, Fachbereich, Firma, `order-test:`-Kennung und Zuteilungshistorie. |
| Mehrere Positionen, keine ausdrückliche Einzelartikelbestätigung, Menge größer eins, Set, alte/fehlende Momentaufnahme, falsche Firma des Fachbereichs | Nur vollständige zugelassene Einzelpositionen erzeugen Fälle; keine Ableitung historischer Angaben aus dem aktuellen Artikel. |
| Nein, rabattierter Eigenbedarf, Eigenbedarf ohne/mit Nullrabatt | Nein und positiver Rabatt sind ausgeschlossen; fehlender und Nullrabatt bleiben ungeklärt; keine Fallanlage. |
| Verkäufer berechtigt / unberechtigt | Berechtigter Verkäufer erhält Vorrang auch bei höherer Falllast; andernfalls nur gültiger Ersatz derselben Firma und desselben Fachbereichs. Ohne gültigen Ersatz bleibt der Fall unzugeteilt. |
| Ersatzlast und Gleichstand | Bei unterschiedlicher Last gewinnt der Partner mit weniger offenen zugeteilten `order-test:`-Fällen; bei gleicher Last die niedrigste ID. Ein weiterer Fall berücksichtigt die bereits erfolgte Zuteilung. Andere Testquellen, bestätigte/abgeschlossene/unzugeteilte Fälle und fremde Firmen beeinflussen die Rangfolge nicht. |
| Sperren, Berechtigungsverlust, Ersatz durch Firma | Aktuelle Berechtigung nach Sperrerwerb; inaktive Partner oder fehlende Grundschulung bzw. fehlender gültiger Besitz werden ausgeschlossen. Interne Umzuteilung ändert Historie/Revision des vorhandenen Falls, eine veraltete oder nicht mehr berechtigte Bestätigung scheitert. |
| Mandantengrenze | Fremder Artikel, Auftrag, Position oder Kandidat kann keine fremde Fallanlage oder Zuteilung bewirken; unveränderte Berechtigung am Bestelleinstieg. |
| Quellenkollision, Wiederholung, Bestellstatus und Altaufträge | Identische numerische Referenzen in allen drei Testquellen ergeben getrennte Fälle; wiederholte Verarbeitung desselben Auftrags liefert denselben Fall ohne neue Historie. Handoff behält positive Referenzen. Statuswechsel und vorhandene Aufträge erzeugen keine neuen Fälle. |
| Parallele Bestellungen | Zwei getrennte Bestellungen ergeben jeweils einen Fall pro relevanter Position. Gleichzeitig wiederholter Shop-Checkout-Schlüssel innerhalb seiner Gültigkeit erzeugt nur einen Auftrag mit seinen Fällen, Zuteilungen und regulären Folgeoperationen. Kein Sperrkonflikt zwischen konkurrierenden A-Aufrufen; parallele Änderungen der tatsächlichen Berechtigung zusätzlich prüfen. |
| Erzwungener Fehler nach der Fallanlage | Kein neuer Auftrag, Fall, keine neue Historie, SALE-Bewegung oder Bestellmail-Auftrag verbleibt nach dem Rollback. Normale Bestellverarbeitung bleibt bei erfolgreicher Bestellung vollständig erhalten. Keine Einschulungsmail, Bonus- oder Poolbuchung. |

Nach den gezielten Prüfungen folgen die vollständige Backend-Testsuite und der Paketbuild
(`./mvnw test -Dquarkus.http.test-port=8091`, `./mvnw package -Dquarkus.http.test-port=8091`
im Verzeichnis `backend`), unabhängiger Diff-Review, `openspec validate add-customer-instruction-process --strict`
und `git diff --check`. Ohne Schemaänderung entfällt eine neue Schema-Migrationsprobe. Die
Prüfergebnisse und etwaige Review-Korrekturen gehören in `tasks.md`, die Übergabe und den
A–D-Aufgabenplan. Erst dann ist 5.5 und damit A lokal abgeschlossen. 5.2 und 2.2 bleiben offen.

## B – Firmenverwaltung, Planungsübergabe 22.12.2026

**Planungsbereit, noch keine freigegebene B-Implementierung.** A wurde lokal mit 28 gezielten
und 613 Gesamtprüfungen abgenommen. Die Firma soll die entstandenen Fälle finden, bearbeiten
und ihren Verlauf nachvollziehen können. Die bereits geprüften Schreiboperationen und die
automatische Zuteilung sind die Grundlage. Die folgenden Empfehlungen sind im nächsten B0-Plan
zu bestätigen; sie verändern keine bereits getroffene Pilotentscheidung.

| Gegenstand | Empfehlung für den B-Pilot / offene Entscheidung |
|---|---|
| Oberfläche | Eigene Firmenansicht „Einschulungen“ mit Liste, Filter und Fall-Details. Eine Navigation zur Bestellung nur bei eindeutig verknüpfter Bestelltestposition. Platzierung und erforderliche sichtbare Felder mit Chris abstimmen; bestehendes PAPO-Design verwenden. |
| Sichtbare Quellen | Lokale `order-test:`-Fälle aus A als normaler Firmenpilot. Die bisherigen synthetischen/stored-test-Fälle bleiben intern für Regressionen; gegebenenfalls klar getrennte Testansicht ausdrücklich entscheiden. Keine Rückverknüpfung eines synthetischen Referenzpaars auf reale Bestell- oder Kundendaten. |
| Freigabe | Firmen-API und Oberfläche zunächst für DEV/TEST und die vorgesehenen Testdaten. Entscheiden, wie der Testzugang in der UI erkennbar ist und wie er sich bei deaktiviertem A-Auslöser verhält. Empfehlung: bestehende lokale Testfälle bleiben in DEV/TEST bearbeitbar, auch wenn keine neuen angelegt werden. Produktive Sichtbarkeit und Quelle gemeinsam mit B-Freigabe planen. |
| Liste/Detail | Fall-ID, positive Auftrags-/Positionsreferenz, Verkäufer, Fachbereich, zugeteilter Partner, Status, Revision, Zeitpunkt, Zuteilungsverlauf, gegebenenfalls Abschluss/Korrektur. Filter nach Status, Fachbereich und Partner; Sortierung mit stabiler ID als Gleichstand. Kundendaten aus dem bestellten Auftragssnapshot nur soweit für die Firmenaufgabe notwendig. Fehlende oder fremde Referenzen dürfen keine Daten fremder Aufträge liefern. Artikelbezeichnung nur mit tatsächlich vorhandener Historie als Snapshot bezeichnen. |
| Aktionen | Zuteilen/Ersetzen über vorhandenes `replace`, ausdrücklicher erfolgloser Abschluss über `closeWithoutEligiblePerson`, Original/Korrektur über `result` und `correctPilot`. Keine neue Durchführung oder Nachweisbestätigung durch die Firmenansicht. Entscheiden, ob neben der bestehenden Zuteilungshistorie ein Grund bei manuellem Ersatz nötig ist. |
| Status | Der Ist-Code kennt `ZUTEILUNG_ERFORDERLICH`, `ZUGETEILT`, `NACHWEIS_VORHANDEN`, `KEINE_BERECHTIGTE_PERSON`. Eine Korrektur ist ein separat gespeicherter Zustand des Ergebnisses, kein neuer Status. Für B vorhandene Zustände und zulässige Aktionen anzeigen; weitere Annahme-/Termin-/Durchführungszustände erst in C planen. |

### Technischer Startpunkt für B0/B1

- `CustomerInstructionService` und `CustomerInstruction`/`InstructionAssignment` sind die
  bestehenden Schreib- und Historienquellen. Die Schreiboperationen sperren Firma und betroffene
  Partner, nutzen `revision` und prüfen den aktuellen Status, die Berechtigung und den Mandanten.
  Die Firma darf keine bereits bestätigte oder erfolglos abgeschlossene Leistung neu zuteilen.
  Eine Korrektur erhält das Original mit Zeitpunkt/Bearbeiter/Grund und sperrt weitere Freigaben.
- Neue Firmen-Resource und DTOs nach vorhandenen Mustern, z. B. `CompanyPartnerTrainingResource`.
  `CurrentCompany.resolve()` und `CurrentActor.name()` aus dem Login beziehen. Keine übergebene
  Firmen-ID oder Bearbeiteridentität akzeptieren. Fall-ID und erwartete Revision für Schreibzugriffe,
  Validierung nach Jakarta Bean Validation. Partnerkandidaten immer auf die Firma begrenzen.
- Ein Kandidaten-Lesezugriff darf nur Vorschläge liefern. Die Entscheidung erfolgt erneut unter
  der bestehenden Sperre beim Speichern; ein inzwischen unberechtigter Partner wird abgewiesen.
  Bestehende automatische Lastwahl bei der Fallanlage bleibt erhalten. Bei späterem manuellen
  Ersatz ändert sich genau derselbe Fall samt Historie; Verkäufer und Leistungsschlüssel bleiben.
- Für den Auftragsbezug ausschließlich `order-test:`-Herkunft mit positiver Bestell-/negativer
  interner Positionsreferenz verarbeiten, die anschließend gemeinsam mit Firma und Position
  gegen die gespeicherte Bestellung geprüft wird. Interne Vorzeichen bleiben Teil des Pilotvertrags;
  DTOs liefern positive Referenzen. Bei einem fehlenden gültigen Bezug keinen fremden Auftragsinhalt
  ableiten. Vor produktiver Nutzung expliziten Herkunfts-/Migrationsvertrag abstimmen (5.2/2.2).
- B nach bestätigtem Lese-/Schreibvertrag ohne neue Schemafelder bevorzugen. Falls Chris neue
  fachliche Angaben verlangt, deren Datenmodell, Migration/Rollback und Tests vorab festlegen.

### Abnahmekriterien, im B-Plan zu konkretisieren

| Fall | Zu prüfen |
|---|---|
| Fallliste und Details | Neue tatsächliche Testbestellung in A erzeugt sichtbaren Fall in der eigenen Firma; Filter, Status und Verlauf stimmen nach Reload. Status ohne Fall bleibt sauber leer. |
| Zugriff | Firma A kann weder Liste/Detail/Historie von Firma B sehen noch deren Fall, Kandidat oder Auftragsposition ändern. Partnerzugang erhält keine Firmenrechte. Synthetische Kollision zeigt keine fremden Bestelldaten. |
| Zuteilung | Berechtigter Kandidat zugeteilt, Historie und Revision aktualisiert; anderer Fachbereich, inaktiv, fehlende Grundschulung/Besitz oder inzwischen verlorene Berechtigung führen zu Fehler. Automatische Zuteilung aus A kann gezielt geändert werden. |
| Revision und Konkurrenz | Zwei Schreibversuche mit derselben Revision dürfen nicht beide wirken. Nach einer Änderung aktuelle Daten zeigen und alte Form zurückweisen. Wiederholung erfolgreicher terminaler Aktion behält das Ergebnis. |
| Erfolgloser Abschluss | Nur ausdrücklich mit gültigem Grund und wenn aktuell kein berechtigter Kandidat besteht. Ein danach berechtigter Kandidat darf nicht automatisch eine weitere Leistung/Bonus erzeugen. |
| Korrektur | Original und getrennte Korrektur mit Grund, Bearbeiter, Datum sichtbar; kein weiterer Ergebnisabruf als neue Freigabe, keine Neuzuteilung eines abgeschlossenen Falls. |
| Oberfläche | 1280 und 390 px, verständliche deutsche Lade-, Leer-, Fehler- und Konfliktzustände. Schutz vor Doppelklick, veralteter Dialoginhalt und Wechsel zwischen Fall-/Firmenansichten. |

### Abhängigkeiten nach B

C benötigt nach B einen geprüften Partner-Zugriffsvertrag. Vor der C-Implementierung P4
(persönliche Identifikation trotz gemeinsamem Partnerkonto), Annahme-/Termin-/Durchführungsstatus,
Änderbarkeit nach Annahme, Mindestangaben, Art/Größe/Aufbewahrung der Belege und Zugriff nach
Neuzuteilung klären. Vorhandene Upload-Validierung und private Ablage prüfen. Für lokale
Testfälle dürfen Annahmen ausdrücklich mit Chris festgelegt werden; echter Identitätsnachweis
und produktive Freigabe hängen von der Firmenantwort ab. `confirmPilot` ist bisher synthetisch.

D folgt nach gültigem, gespeichertem C-Bestätigungsereignis. Vor D Text, Empfänger,
einmaligen Versandauftrag, Wiederholung, Testumleitung und Sichtbarkeit von Fehlern planen.
Kundenantwort bleibt optional. Gemeinsamer Testverbraucher mit Tobias muss Original und Korrektur
einmalig verarbeiten; Zahlung, Bonus, Pool, Storno und Retouren bleiben eigene Firmenfragen.
Die detaillierte Aufgaben- und Modellverteilung steht im
[A–D-Aufgabenplan](../../../Specification/AUFGABENPLAN_2026-12.md#4c2--reihenfolge-a-bis-d).

## B0 – Bestätigter Vertrag für die Firmenverwaltung, 22.12.2026

Ersetzt die Empfehlungen der Planungsübergabe, wo sie abweichen. Entscheidungen von Chris:

| Gegenstand | Entscheidung |
|---|---|
| Quellen | Nur `order-test:`-Fälle (`orderReference > 0`, `positionReference < 0`). Synthetische und stored-test-Fälle liefern über diese API 404, lesend und schreibend. |
| Verfügbarkeit | Nur DEV/TEST. Im Normalbetrieb antwortet jede Route der Firma mit 404; Menüpunkt und Route gibt es im Frontend nur lokal (`isLocalDev`). Bestehende Fälle bleiben bearbeitbar, wenn `papo.instruction.pilot.articles` leer ist. |
| Kundendaten | Name und volle Lieferadresse aus der Momentaufnahme der Bestellung, nur im Falldetail. Die Liste zeigt keine Kundendaten. |
| Grund beim Zuteilen/Ersetzen | Optional, leer = kein Grund, sonst 3 bis 500 Zeichen. Neue nullable Spalte. |
| Git | A ist lokal committet (`b2ffaa4`), B folgt als eigener Commit auf demselben Branch. |

### REST-Vertrag

Rolle `company`; Firma aus `CurrentCompany`, Bearbeiter aus `CurrentActor`. Alle Schreibzugriffe
liefern das neue Detail zurück.

| Route | Inhalt |
|---|---|
| `GET /api/company/instructions` | Zeilen, neueste zuerst (`createdAt`, dann `id`, absteigend) |
| `GET /api/company/instructions/{id}` | Detail |
| `PUT /api/company/instructions/{id}/assignment` | `{revision, partnerId, reason?}` → `replace` |
| `POST /api/company/instructions/{id}/closure` | `{revision, reason}` → `closeWithoutEligiblePerson` |
| `POST /api/company/instructions/{id}/correction` | `{revision, reason}` → `correctPilot` |

- **Zeile:** `id, orderId, articleName, areaId, areaName, sellerId, sellerName, assignedPartnerId,
  assignedPartnerName, status, corrected, createdAt`.
- **Detail:** `row, revision, articleNumber, customerName, deliveryAddress, history[], candidates[],
  result, correction`. `history`: Partnername, Zeitpunkt, Bearbeiter (`null` = automatisch), Grund.
  `candidates` nur bei offenen Fällen: berechtigte Partner mit ID, Name, Partnernummer und Zahl offener
  Bestelltestfälle, sortiert nach Last und ID wie bei der automatischen Wahl. `result`: Zeitpunkt,
  Bearbeiter, Grund (nur beim Abschluss). `correction`: Zeitpunkt, Bearbeiter, Grund.
- Artikelname und -nummer sind der heutige Stand, die Bestellposition speichert keinen Namen.
- Der Auftragsbezug wird immer über Position, Auftrag **und** Firma gemeinsam gelesen. Fehlt die
  Position, bleiben Artikel- und Kundenfelder `null`; der Fall bleibt bearbeitbar.

### Umsetzung

- `CompanyInstructionService` kapselt Lesen und die Prüfung „eigener Bestelltestfall“. Diese Prüfung ist
  eine Zählabfrage: Ein vorab geladener Fall bliebe im Persistenzkontext und die Revisionsprüfung nach der
  Firmensperre würde den alten Stand vergleichen. Die Herkunftsspalten sind unveränderlich, die Prüfung
  braucht daher keine Sperre.
- Die Schreibregeln bleiben in `CustomerInstructionService`. Kandidatenabfrage und Lastzählung aus A werden
  dort zu gemeinsamen Hilfsmethoden; die Kandidatenliste im Detail liest ohne Sperre und ist ein Vorschlag.
- Die Auswahl des bereits zugeteilten Partners ändert nichts und erzeugt keinen Verlauf. Die Oberfläche
  bietet ihn nicht an.
- Aktionen in der Oberfläche: offen → zuteilen/ersetzen; offen ohne Kandidaten → erfolglos abschließen;
  Ergebnis ohne Korrektur → korrigieren. Nach jeder fachlich abgelehnten Aktion (400, 404, 409) lädt die
  Ansicht den Fall neu, denn verlorene Berechtigung meldet `replace` mit 400.
- Reihenfolge der Prüfungen: Betriebsmodus, Firma, Eingaben, Herkunft, danach die vorhandenen Regeln.
  `revision` ist im DTO ein `Long` und Pflicht; ein fehlender Wert darf nicht als 0 gelten.
- Ein Grund wird getrimmt und wie bei Abschluss und Korrektur auf Länge und NUL-Zeichen geprüft, mit
  eigener Meldung.
- Schema: `instruction_assignment.reason varchar(500) null`, durch Hibernate `update` ergänzt. Der alte
  Stand ignoriert die Spalte; Rollback ohne SQL.

- Filter: Status und Fachbereich als Auswahl, „Zugeteilt an“ als Textfilter. Eine Auswahl der Partner würde
  sich mit jeder Zuteilung ändern und die gesetzten Filter löschen.

### Abnahme

Die Matrix der Planungsübergabe gilt mit diesen Ergänzungen: Fremde und nicht-`order-test:`-Fälle ergeben
bei allen fünf Routen 404; Partnerrolle 403; Grund wird gespeichert und angezeigt; gepacktes Backend liefert
404; fehlende Position bleibt sichtbar und zuteilbar; wiederholter Abschluss und wiederholte Korrektur
liefern dasselbe Ergebnis; „Auslöser später aus“ wird im Test zur Laufzeit geprüft, weil DEV das Schema bei
jedem Start neu anlegt; PostgreSQL-Upgrade A → B, Rollback auf A und erneutes B erhalten Fall und Verlauf.

## C0 – Vertrag für Durchführung und Nachweis, 22.12.2026

Pilotentscheidungen von Chris; die Firma klärt P4 vor dem Echtbetrieb:

| Gegenstand | Entscheidung |
|---|---|
| Identität (P4) | Gemeinsames Partnerkonto plus eingegebener Name der ausführenden Person. Der Login wird mitgespeichert. Das ist kein Identitätsnachweis. |
| Neuzuteilung | Bis zur Bestätigung möglich, auch nach der Annahme. |
| Nachweis | Onlineformular oder Papierformular als PDF, JPEG oder PNG, höchstens 10 MiB. |

Technische Festlegungen:

- **Status:** Kein neuer Statuswert. Annahme und Termin stehen am aktuellen Zuteilungseintrag; die Oberfläche zeigt
  `ZUGETEILT` als „Zugeteilt“, „Angenommen“ oder „Terminiert“. Eine Neuzuteilung erzeugt einen neuen Eintrag und
  beginnt damit ohne Annahme, die frühere bleibt im Verlauf. Ein neuer Enum-Wert würde nach einem Rollback den
  Start des alten Stands verhindern, weil dieser den CHECK-Constraint neu aufbaut. `DURCHGEFUEHRT` und
  `NACHWEIS_VORHANDEN` fallen zusammen, weil die Bestätigung nur mit Nachweis möglich ist.
- **Zugriff:** Partner aus `CurrentPartner`. Sichtbar sind nur Bestelltestfälle, die aktuell diesem Partner zugeteilt
  und nicht erfolglos abgeschlossen sind. Alles andere ergibt 404, auch der Nachweis nach einer Neuzuteilung.
- **Kundendaten für den Partner:** Name und Lieferadresse der Bestellung im Detail, Telefonnummer ab der
  Annahme. Die Liste enthält keine Kundendaten. Verlauf, Gründe der Firma und Kandidaten sieht der Partner nicht.
- **Annahme** prüft Zuteilung, Revision und Berechtigung und erhöht die Revision des Falls. Ein erneuter Aufruf
  ändert nur den Termin. Ein Termin liegt heute oder später.
- **Bestätigung** setzt die Annahme voraus und nutzt die vorhandene Prüfung in `confirmPilot`. Pflicht sind Name,
  Durchführungsdatum (Tag der Fallanlage bis heute) und die ausdrückliche Bestätigung; eine Bemerkung ist optional.
  Die Belegreferenz enthält Art und SHA-256 über alle Angaben und die Datei. Eine identische Wiederholung liefert
  damit dasselbe Ergebnis, eine abweichende 409. Nachweis und Bestätigung entstehen in einer Transaktion.
- **Datei:** Prüfung, Größenlimit, Dateiname und Download-Header des Gewerbenachweises werden wiederverwendet, die
  Speicherung ist getrennt. Ein Nachweis ist nach der Bestätigung unveränderlich. Aufbewahrungsfristen legt die Firma fest.

| Route | Inhalt |
|---|---|
| `GET /api/partner/instructions`, `GET …/{id}` | eigene Fälle und Detail |
| `PUT /api/partner/instructions/{id}/acceptance` | `{revision, appointmentOn?}` |
| `POST /api/partner/instructions/{id}/confirmation` | multipart: `revision, proofType (ONLINE/PAPER), performedBy, performedOn, note?, confirmed, file?` |
| `GET /api/partner/instructions/{id}/proof` | Papierformular |
| `GET /api/company/instructions/{id}/proof` | Papierformular für die Firma |

Das Firmendetail ergänzt Annahme und Termin je Verlaufseintrag und die Angaben des Nachweises.
Ergänzungen aus dem Planreview:

- Vorprüfungen zählen nur; Fall und Zuteilungseintrag werden erst nach der Firmensperre geladen. Die Annahme
  erhöht die Revision sofort (`PESSIMISTIC_FORCE_INCREMENT`), damit die Antwort den neuen Wert enthält.
- Datei lesen, prüfen und hashen erfolgt vor der Sperre. Der Hash umfasst längenmarkierte, bereinigte Felder
  und den Dateiinhalt, nicht den Dateinamen. Ein Nachweis wird nur angelegt, wenn noch keiner existiert;
  zusätzlich ist `instruction_id` eindeutig.
- Name höchstens 120 Zeichen ohne Steuerzeichen, Bemerkung höchstens 1000 Zeichen ohne NUL. Onlineformular mit
  Datei, fehlende oder fehlerhafte Angaben ergeben 400.
- Die Telefonnummer ist der aktuelle Stand des Endkunden, weil die Bestellung keine speichert. Sie ist ab
  der Annahme sichtbar, auch nach der Bestätigung (Entscheidung von Chris, 22.12.2026).
- Nach einer Korrektur ergibt auch eine identische Wiederholung 409. Der Partner sieht „Korrigiert“ ohne Grund.
- „Heute“ und der Tag der Fallanlage gelten in Europe/Vienna. Ein Aufruf ohne Termin löscht den Termin.

Ablehnen durch den Partner ist nicht vorgesehen (von Chris bestätigt, 22.12.2026); er wendet sich an die Firma, die neu zuteilt.

## D0 – Vertrag für die Mails, 22.12.2026

Entscheidungen von Chris:

| Gegenstand | Entscheidung |
|---|---|
| Empfänger nach Bestätigung | Endkunde und Firma (Adresse für Bestellhinweise) |
| Inhalt für den Endkunden | Artikel, Bestellnummer, Datum, ausführende Person, Partner, Bemerkung, Papierformular als Anhang, Firmenkontakt |
| Inhalt für die Firma | gleiche Angaben und Name des Endkunden, ohne Anhang |
| Hinweis für den Partner | Das Formular sagt vor der Bestätigung, dass Bemerkung und Papierformular an den Endkunden gehen. |
| Korrektur nach dem Versand | Korrekturmail nur an den Endkunden. Die Firma wählt je Fall, ob der Grund enthalten ist (Vorgabe: nein). |
| Korrektur vor dem Versand | Die erste Kundenmail wird gestoppt, eine Korrekturmail entfällt. |
| Korrektur bei wartender Firmenmail | Auch diese wird gestoppt. |
| Zustellung unklar (z. B. Zeitüberschreitung) | Die Korrekturmail geht trotzdem hinaus. |
| Anhang vom Mailserver abgelehnt | Fehler „Anhang zu groß“ im Fall, kein Versand ohne Anhang. |
| Fehler oder fehlende Adresse | Status im Fall, automatische Wiederholung, erneutes Senden durch die Firma. Die Bestätigung bleibt gültig. |
| Kontakt | Neue optionale Felder „Kontakt-E-Mail für Endkunden“ und „Kontakt-Telefon“ im Firmenprofil; ohne Angaben nur der Firmenname |
| Gegenbestätigung | später, eigener Schritt |

Technische Festlegungen:

- `InstructionEmail` nutzt die vorhandene Outbox (`OutboxEmail`, `OutboxDelivery`): Testumleitung, Wiederholungen,
  Maskierung und 90 Tage Adressaufbewahrung wie bei den Bestell-Mails. Eindeutig je Fall, Art und Empfänger.
- Die Zeilen entstehen in der Transaktion der Bestätigung oder Korrektur. Eine wiederholte Bestätigung erzeugt keine
  zweite Mail. Inhalt und Anhang werden erst beim Versand aus Fall, Nachweis und Bestellung gelesen.
- Eine fehlende Kundenadresse erzeugt eine sichtbare Zeile `NO_RECIPIENT`. Erneut senden geht bei fehlgeschlagenen und
  nicht gesendeten Mails, außer bei gestoppten, und nimmt die aktuelle Adresse.
- Jede erste Mail zählt mögliche Zustellungen: plus eins beim Aufbereiten, minus eins bei einem eindeutigen Fehler
  (nicht erreichbar, Anmeldung, jede ablehnende Serverantwort, zu groß). Zeitüberschreitung und Absturz bleiben so als „unklar“ erkennbar.
- Die Korrektur setzt wartende, fehlgeschlagene und übersprungene erste Mails auf `SKIPPED/SUPERSEDED`. Die
  Korrekturmail entsteht nur, wenn die Kundenmail gesendet wurde, gerade gesendet wird oder unklar ist.
- Unmittelbar vor jedem Versand prüft die Outbox erneut: Eine erste Mail zu einem korrigierten Fall wird gestoppt, eine
  Korrekturmail ohne mögliche erste Zustellung ebenfalls. Der Versand läuft wie bisher in genau einer Instanz.
- Erneutes Senden schließt `SUPERSEDED` auch im bedingten Update aus. Fall, Mail und Firma müssen zusammenpassen.
- Fehler beim Aufbereiten zählen für alle Outboxen als Versuch (`RENDER_FAILED`). Bisher brachen sie den Durchlauf ab
  und wiederholten sich endlos.
- `shareReason` wird am Fall gespeichert; eine Wiederholung mit anderer Auswahl ergibt 409.
- Die Korrekturmail geht an die aktuelle Adresse des Endkunden (Entscheidung von Chris, 22.12.2026), auch wenn die
  erste Mail an eine frühere Adresse ging.
- Mails mit Anhang haben fünf Minuten Zeit, andere weiter 30 Sekunden.
- Eine Korrektur eines Abschlusses ohne berechtigte Person erzeugt keine Mail, weil der Endkunde nie eine bekam.
- Der Anhang kann bis 10 MiB groß sein. Lehnt der Mailserver ihn ab, steht der Fehler im Fall.
- Route: `POST /api/company/instructions/{id}/emails/{emailId}/retry` → Detail. `correction` erhält `shareReason`.

## Nachtrag aus dem Gesamtreview A bis D, 22.12.2026

- **Betriebsmodus:** Bestellauslöser, REST und Mailversand nutzen dieselbe Prüfung `CustomerInstructionService.pilotMode()`.
  Erlaubt sind nur DEV und TEST; der Mailversand war bisher nicht gesperrt.
- **Lesezugriff des Partners:** Detail und Nachweis lesen den Fall in einer Abfrage mit Firma, Partner, Herkunft und Status
  unter einer geteilten Zeilensperre. Getrenntes Prüfen und Laden konnte während einer Neuzuteilung Daten des neuen
  Stands an den bisherigen Partner geben.

## Übergabe an die Provision (2.5), 22.12.2026

**Tobias hat am 22.12.2026 grundsätzlich zugestimmt.** Chris hat entschieden: nur ein automatischer Test, kein sichtbarer Teil im Portal; die
Provision holt fertige Ergebnisse ab, damit ein Fehler dort keine Bestätigung verhindert.

- **Lücke heute:** `result(companyId, caseId)` verlangt die Fallnummer. Neu wäre eine interne Abfrage, die alle fertigen
  Ergebnisse einer Firma mit ihrer Korrektur in fester Reihenfolge liefert. Eine Abfrage „seit dem letzten Mal“ reicht nicht,
  weil eine Korrektur zu einem alten Fall später dazukommen kann.
- **Genau einmal:** Der Empfänger speichert Firma, Leistungskennung und Art (Ergebnis oder Korrektur) eindeutig und in
  derselben Transaktion wie seine Verarbeitung. Gebucht wird nur, wenn der Schlüssel dabei neu entstanden ist. Der Einschulungsteil merkt sich nicht, was abgeholt wurde.
- **Korrektur:** Vor der Verarbeitung entfällt die Freigabe. Danach verweist die Gegenbuchung auf das Original.
- **Testverbraucher:** nur im Testcode, mit eigener Tabelle. Er spielt nach: zweimal abholen, gleichzeitig abholen, Absturz vor
  dem Speichern, Korrektur vorher und nachher, Abschluss ohne berechtigte Person, zwei Firmen mit gleicher Leistungskennung.
- **Durchführungsdatum:** Die Übergabe liefert auf Wunsch von Tobias zusätzlich `performedOn`, den Tag der Durchführung aus
  dem Nachweis. `completedAt` ist nur der Zeitpunkt der Bestätigung oder des Abschlusses. Bei einem Abschluss ohne
  berechtigte Person und bei älteren synthetischen Fällen ohne Nachweis bleibt `performedOn` leer.
- **Zuständigkeit:** Tobias baut das eindeutige Speichern mit der Bonusbuchung in die Provision ein. Die Felder dafür gibt es
  dort heute noch nicht. Bis dahin prüft der Testverbraucher den Vertrag.
- **Neue Zuteilung nach einer Korrektur:** heute nicht möglich. Entscheidet sich die Firma dafür (Frage 26 im
  [Fragebogen](../../../Documentation/Fuer_Kunden/Quellen/Firmentermin_Fragebogen.md)), braucht der Schlüssel zusätzlich eine laufende Nummer.
- **Nicht enthalten:** Betrag, Satz (BP8), Zahlungsprüfung (K7, P1), Rückabwicklung (P3), Bonuspool, echte Buchung.
