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
