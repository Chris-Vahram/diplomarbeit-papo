# customer-double-opt-in Specification

## Purpose
Double opt-in for end customers created in the partner portal: mandatory authorization on creation, confirmation e-mail and public confirmation page, order block until confirmation, partial deletion after the deadline, one reminder and final deletion. Shop end customers have no DOI.
## Requirements
### Requirement: Mandatory authorization on end-customer creation
Creating a portal end customer SHALL require four ticked checkboxes: the authorization text („Ich bestätige, dass mich die betreffende Person ausdrücklich dazu beauftragt bzw. ermächtigt hat, ihre Daten zur Registrierung bei <Firmenname> einzugeben und in ihrem Namen eine Bestellung vorzubereiten bzw. durchzuführen.“), Datenschutzerklärung, Widerruf and AGB, each linked to the company's text where one exists. The server SHALL reject a creation request without all four confirmations and SHALL NOT persist a customer in that case. For each accepted creation the system SHALL store an authorization record with partner id, partner login subject, timestamp, a technical process id, the version of the authorization text and the versions of the confirmed Datenschutz, Widerruf and AGB texts. The authorization record SHALL contain no end-customer personal data and SHALL be kept when the customer is deleted.

#### Scenario: Creation without all checkboxes
- **WHEN** a partner submits a new end customer with one of the four checkboxes not ticked
- **THEN** the form blocks submission with a German message and an API request without all four confirmations is rejected with 400 and nothing is saved

#### Scenario: Authorization is recorded
- **WHEN** a partner creates an end customer with all four checkboxes ticked
- **THEN** an authorization record with partner, login, timestamp, process id and the four text versions exists for that customer

#### Scenario: Placeholder legal texts
- **WHEN** the company has not yet maintained its Datenschutz, Widerruf or AGB text
- **THEN** creation is still possible and the recorded version marks the text as placeholder

### Requirement: DOI status lifecycle
Every portal end customer SHALL have a DOI status `DOI_OFFEN`, `DOI_BESTAETIGT` or `DOI_ABGELAUFEN`. A newly created portal end customer SHALL start in `DOI_OFFEN` with a deadline of 14 calendar days after creation of the confirmation link. Shop end customers SHALL have no DOI status and are not subject to this capability. The partner customer list SHALL show the DOI status in German („Wartet auf Bestätigung bis <Datum>“, „Bestätigt“, „Abgelaufen – Reminder bis <Datum> möglich“) and mark legacy customers as „Bestand vor DOI“.

#### Scenario: New customer waits for confirmation
- **WHEN** a partner creates a portal end customer
- **THEN** the customer has status `DOI_OFFEN`, a deadline 14 days later, and the list shows „Wartet auf Bestätigung“ with that date

#### Scenario: Shop customer unaffected
- **WHEN** a shop order creates an end customer
- **THEN** that customer has no DOI status, no DOI mail is sent and no order block applies

### Requirement: DOI confirmation e-mail
On creation of a portal end customer the system SHALL queue a DOI e-mail to the customer's address. The e-mail SHALL state that the registration with the company was prepared by the named partner, SHALL contain the privacy information with a directly reachable link to the company's privacy policy, the confirmation link and the deadline date, and SHALL name the dates on which the data are deleted without confirmation. It SHALL be an HTML e-mail with the confirmation link as a button and a plain-text alternative carrying the same content. The e-mail SHALL be sent through the existing mail outbox, including retry and redirect mode.

#### Scenario: DOI mail content
- **WHEN** a portal end customer is created
- **THEN** a DOI mail is queued naming the partner and the company, with privacy information, privacy-policy link, confirmation button and deadline
- **AND** it names the deletion dates for address and phone and for name and e-mail

#### Scenario: Redirect mode
- **WHEN** the deployment runs with mail redirect enabled
- **THEN** the DOI mail is delivered to the configured test inbox instead of the customer

### Requirement: Partner notice on customer creation
On creation of a portal end customer the system SHALL queue an e-mail to the partner confirming that the customer was recorded and stating explicitly that orders for this customer are only possible after the customer has confirmed the link in the DOI e-mail.

#### Scenario: Partner is informed
- **WHEN** a partner creates a portal end customer
- **THEN** a mail to the partner is queued containing the customer's name and the notice that ordering is blocked until confirmation

### Requirement: Public confirmation page
The system SHALL provide a public page without login reached through the confirmation link. Opening the page SHALL NOT confirm anything by itself; the page SHALL show the company, the preparing partner, the company's privacy policy and a „Registrierung bestätigen“ button, and only the button SHALL confirm. A valid confirmation SHALL set the status to `DOI_BESTAETIGT` and store the confirmation time. Tokens SHALL be random, stored only as hash, single-use and bound to their deadline. Unknown, used or expired tokens SHALL show one neutral German message without revealing customer data. The page SHALL be reachable independently of the shop kill switch.

#### Scenario: Customer confirms
- **WHEN** the customer opens a valid link and clicks „Registrierung bestätigen“
- **THEN** the status becomes `DOI_BESTAETIGT`, the confirmation time is stored and the page shows a German success message

#### Scenario: Link prefetch does not confirm
- **WHEN** a mail scanner or browser loads the confirmation page without clicking the button
- **THEN** the customer's status stays unchanged

#### Scenario: Invalid or expired link
- **WHEN** a link is unknown, already used or past its deadline
- **THEN** the page shows „Dieser Link ist ungültig oder abgelaufen.“ and no customer data

### Requirement: Order block until DOI confirmation
The system SHALL reject every order for a portal end customer whose status is not `DOI_BESTAETIGT`, both for partner orders and company manual orders, with status 409 and the German message „Bestellung erst nach Bestätigung durch den Endkunden möglich.“ No order, order item, commission record or e-mail SHALL be created in that case. The partner's own customer (origin `SELF`) SHALL need no double opt-in and SHALL get no DOI status, DOI mail, reminder, expiry or deletion.

#### Scenario: Order for unconfirmed customer
- **WHEN** a partner submits an order for a customer in `DOI_OFFEN` or `DOI_ABGELAUFEN`
- **THEN** the request is rejected with 409 and the German message, and nothing is persisted

#### Scenario: Order for confirmed customer
- **WHEN** a partner submits a valid order for a customer in `DOI_BESTAETIGT`
- **THEN** the order is created as before

#### Scenario: Own order without DOI
- **WHEN** a partner with complete master data submits an order for their own customer
- **THEN** the order is created without any DOI check

### Requirement: Expiry with partial deletion
A scheduled job SHALL move every customer in `DOI_OFFEN` whose deadline has passed to `DOI_ABGELAUFEN`. In the same transaction it SHALL delete all customer data except customer type, company name, last name, first name and e-mail (in particular salutation, telephone, billing address, delivery address and language), invalidate the open token and write a deletion log entry. A customer in `DOI_ABGELAUFEN` SHALL NOT be editable and SHALL NOT be orderable.

#### Scenario: Deadline passes
- **WHEN** 14 days have passed since the DOI link was created without confirmation
- **THEN** the customer is `DOI_ABGELAUFEN`, salutation, telephone, both addresses and language are removed, customer type, company name, name and e-mail remain, and a deletion log entry exists

#### Scenario: Expired company customer stays recognisable
- **WHEN** a customer of type „Firma“ expires
- **THEN** the partner's overview still shows its company name

#### Scenario: Expired customer cannot be edited
- **WHEN** a partner sends an update for a customer in `DOI_ABGELAUFEN`
- **THEN** the request is rejected with 409 and nothing changes

### Requirement: One reminder after expiry
For a customer in `DOI_ABGELAUFEN` the owning partner SHALL be able to send exactly one reminder. The reminder SHALL create a new confirmation link valid for 7 days from its creation and queue a reminder e-mail with the same content requirements as the DOI e-mail. A second reminder request or a reminder for a customer in another status SHALL be rejected with 409. Confirming the reminder link SHALL set `DOI_BESTAETIGT` and queue an e-mail to the partner stating that the customer confirmed and that the deleted data must be entered again.

#### Scenario: Partner sends reminder
- **WHEN** the partner clicks „Reminder senden“ for an expired customer
- **THEN** a new 7-day link is created, the reminder mail is queued and the action is no longer offered for that customer

#### Scenario: Second reminder
- **WHEN** the partner requests a reminder for a customer that already received one
- **THEN** the request is rejected with 409

#### Scenario: Customer confirms after reminder
- **WHEN** the customer confirms the reminder link
- **THEN** the status becomes `DOI_BESTAETIGT`, the partner receives a mail asking to complete the data, and the list marks the customer „Daten unvollständig“ until address is entered again

### Requirement: Final deletion
A scheduled job SHALL delete every customer in `DOI_ABGELAUFEN` whose reminder deadline has passed, or which reached `DOI_ABGELAUFEN` more than 7 days ago without a reminder. Deletion SHALL remove the customer record, its tokens and its queued customer e-mails, and SHALL write a deletion log entry with status `GELOESCHT`. Deletion log entries SHALL contain the customer id, partner id, company, previous status and timestamps only, no personal data.

#### Scenario: No confirmation after reminder
- **WHEN** 7 days have passed since the reminder link was created without confirmation
- **THEN** the customer no longer exists, the partner list no longer shows it, and a deletion log entry with status `GELOESCHT` exists

#### Scenario: No reminder sent
- **WHEN** a customer stays in `DOI_ABGELAUFEN` for 7 days without a reminder
- **THEN** the customer is deleted with a `GELOESCHT` log entry

### Requirement: E-mail change restarts DOI
Changing the e-mail address of a portal end customer SHALL set the status to `DOI_OFFEN`, invalidate any open token, create a new link with a new 14-day deadline and queue a new DOI e-mail and partner notice. This SHALL apply to confirmed and legacy customers as well, and SHALL apply equally when the owning partner or the company changes the e-mail address. The DOI e-mail SHALL keep naming the owning partner.

#### Scenario: Confirmed customer gets new address
- **WHEN** a partner changes the e-mail of a `DOI_BESTAETIGT` customer
- **THEN** the customer is `DOI_OFFEN`, orders are blocked and a DOI mail goes to the new address

#### Scenario: Company changes the address
- **WHEN** the company changes the e-mail of a `DOI_BESTAETIGT` customer
- **THEN** the customer is `DOI_OFFEN`, orders are blocked, a DOI mail naming the owning partner goes to the new address and the partner notice is queued

#### Scenario: Unchanged address
- **WHEN** a partner edits other fields but leaves the e-mail unchanged
- **THEN** the DOI status stays unchanged and no mail is queued

### Requirement: Legacy portal customers
Portal end customers that existed before this capability SHALL be migrated once to `DOI_BESTAETIGT` with a legacy flag and without authorization record. The migration SHALL be idempotent.

#### Scenario: Migration of existing customers
- **WHEN** the backend starts on a database with portal customers without DOI status
- **THEN** those customers are `DOI_BESTAETIGT`, flagged as legacy and remain orderable
