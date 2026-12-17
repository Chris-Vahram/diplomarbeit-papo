## Why

The company's specification (Pflichtenheft V1.2, §11 and §15, module B) makes training and ownership of qualifying goods the basis for the partner's training entitlement per Fachbereich ("Einschulungsberechtigung"), for the public Fachbereich icons (§11.2, task 5T.1, Tobias) and later for the training bonus (§11.4, part of Tobias' commission work). Task 4C of the task plan: data model plus company maintenance only.

## What Changes

- Company records trainings per partner and Fachbereich: date and kind (`GRUNDSCHULUNG` or `WIEDERHOLUNG`); corrections by deleting a wrong entry.
- Derived training state per partner and Fachbereich (§11.2): none, basic training done, basic training plus repetition within the last 365 days ("Krönchen").
- Company maintains two independent article facts: “Besitz qualifiziert” and “Einschulung erforderlich”. Assignment to a Fachbereich is required for qualification.
- Company records ownership of qualifying articles per partner ("Warenbesitz") with status `AKTIV` or `BEENDET` and start/end date; the Fachbereich is stored on the ownership at recording time (§15).
- Derived training entitlement per Fachbereich (§11.3): basic training done AND at least one active, already started ownership in the same Fachbereich AND partner active. The crown has no effect.
- Company sees the matrix partner × Fachbereich (training state, ownership, entitlement) in the partner dialog "Schulungen".

**Scope cut against the task plan:** the task plan lists the Einschulungsvorgang under 4C. This change delivers Schulung and Warenbesitz only; the Einschulungsvorgang object moves to a follow-up task 4C.2 in `add-customer-instruction-process`. Plan the handoff in parallel with 4T.1. Actual commission integration depends on Tobias and confirmed rules.

Not in this change (each needs company rules or belongs to Tobias): the training process ("Einschulungsvorgang", §11.4–11.6: assignment, status chain, online form, paper proof, customer mail, training bonus), public icons (5T.1), partner-side views, derivation of ownership from orders, loan processes (§12/13).

## Capabilities

### New Capabilities

- `partner-training`: trainings, ownership of qualifying goods and derived training entitlement per partner and Fachbereich.

### Modified Capabilities

- `product-management`: ownership and instruction flags on articles.

## Impact

- Backend: new entities `PartnerTraining`, `PartnerOwnership`; `Product.qualifiesOwnership`; new company resources under `/api/company/partners/{id}/training`; service computing state and entitlement; tenant scoping via `PartnerService.findOrThrow` and company-scoped Fachbereich/article lookups.
- Frontend: partner list dialog "Schulungen" (company), article form checkbox "Qualifizierende Ware".
- Schema: two new tables, two nullable boolean columns on `product` (null = unclassified). No migration of existing data.
