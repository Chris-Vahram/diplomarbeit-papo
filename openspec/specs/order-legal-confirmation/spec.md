# order-legal-confirmation Specification

## Purpose
Mandatory three-checkbox confirmation before a partner or company submits a portal order for an end customer, enforced by the server and recorded per order.

## Requirements
### Requirement: Confirmation before submitting an order for an end customer
Before a portal order for an end customer is submitted, the system SHALL show, in the same view as the final submission action and above it, the end customer's billing and delivery address („Rechnungs- und Lieferadresse“), the cart contents (in the partner wizard in the preceding „Übersicht“ step, immediately before the confirmation step), the notice „Sie sind dabei, eine Bestellung an eine fremde Adresse zu tätigen. Rechtlich ist das nur gestattet, wenn Sie das Einverständnis Ihres Kunden dafür haben. Bitte überprüfen Sie vor dem Auslösen der Bestellung die Rechnungs- und Lieferanschrift sowie den Inhalt der Bestellung.“ and three unticked mandatory checkboxes:
1. „Ich bestätige, dass ich zur Bestellung an eine fremde Adresse berechtigt bin.“
2. „Der Endkunde wurde über die Widerrufsbelehrung informiert.“ with a link to the current Widerrufsbelehrung
3. „Der Endkunde hat die AGB akzeptiert.“ with a link to the current AGB

This SHALL apply to partner orders and to manual orders created by the company. Shop orders SHALL NOT be affected.

#### Scenario: Partner reaches the review
- **WHEN** a partner reaches the „Bestätigung“ step of the order wizard
- **THEN** notice and the three unticked checkboxes are shown above „Bestellung aufgeben“, after address and cart were shown in „Übersicht“

#### Scenario: Company manual order
- **WHEN** the company prepares a manual order for a partner's end customer
- **THEN** the dialog shows address, cart, notice and the same three checkboxes before the submission action

### Requirement: Server rejects incomplete confirmation
The server SHALL reject a portal order request whose confirmation does not have all three checkboxes ticked with status 400 and the German message „Bitte alle drei Bestätigungen setzen.“. It SHALL NOT create an order, commission record, mail or confirmation record in that case. The form SHALL keep the submission action disabled until all three checkboxes are ticked.

#### Scenario: One checkbox missing (T-25)
- **WHEN** a partner submits an order with the AGB checkbox not ticked
- **THEN** the submission action stays disabled, and an API request without it is rejected with 400 and nothing is stored

#### Scenario: Confirmation object missing
- **WHEN** an API request for a portal order contains no confirmation
- **THEN** it is rejected with 400 and nothing is stored

### Requirement: Confirmed legal text versions must be current
The order request SHALL carry the versions of AGB and Widerrufsbelehrung that were displayed. If either differs from the company's current version, the server SHALL reject the request with 409 and „Die Rechtstexte wurden geändert, bitte neu bestätigen.“ and store nothing. The form SHALL then reload the texts, untick checkboxes 2 and 3 and keep the cart.

#### Scenario: AGB changed while reviewing
- **WHEN** the company saves new AGB after the partner opened the review and the partner then submits
- **THEN** the request is rejected with 409, no order exists, and the review shows the new AGB link with checkboxes 2 and 3 unticked

### Requirement: Confirmation record per order
For every accepted portal order the system SHALL store, in the same transaction as the order, a confirmation record with order id, partner id, end-customer id, company id, confirming role (partner or company), login subject, timestamp, the state of the three checkboxes, the version of the notice text (covering notice and checkbox wording) and the versions of the confirmed AGB and Widerrufsbelehrung. The record SHALL contain no end-customer personal data. A rolled-back order SHALL leave no record.

#### Scenario: Partner order recorded
- **WHEN** a partner submits a complete confirmation and the order is created
- **THEN** exactly one confirmation record with role partner, the partner's login, timestamp, three ticked checkboxes and the three versions exists for that order

#### Scenario: Company order recorded
- **WHEN** the company creates a manual order with complete confirmation
- **THEN** the confirmation record names role company and the company user's login

#### Scenario: Order fails after confirmation
- **WHEN** the confirmation is complete but the order is rejected (e.g. article not enabled)
- **THEN** neither order nor confirmation record is stored

### Requirement: Company sees the confirmation
The company's order detail SHALL show for portal orders „Bestätigt am <Datum> <Uhrzeit> durch <Rolle> (<Login>)“ with the AGB and Widerrufsbelehrung versions linked to their public pages, and „Keine Bestätigung (vor Einführung)“ for portal orders without a record. Shop orders SHALL show no confirmation line. Partners SHALL NOT see the confirmation record. User-facing texts SHALL NOT reference specification sections.

#### Scenario: Company opens a confirmed order
- **WHEN** a company user opens a portal order created after this change
- **THEN** the detail shows date, time, role, login and both linked versions

#### Scenario: Legacy order
- **WHEN** a company user opens a portal order created before this change
- **THEN** the detail shows „Keine Bestätigung (vor Einführung)“

### Requirement: Placeholder legal texts are flagged
If the company has not maintained its AGB or Widerrufsbelehrung, the review, the company dialog, the public legal-text page and the customer confirmation mail SHALL show „Platzhalter – kein gültiger Rechtstext. Testbetrieb: Es wird keine echte Bestellung ausgelöst.“ Orders SHALL remain possible and the recorded version SHALL be `PLATZHALTER`.

#### Scenario: Demo without legal texts
- **WHEN** a partner reviews an order while the company has no AGB text
- **THEN** the placeholder notice is shown, the order can be submitted and the record stores `PLATZHALTER` as AGB version
