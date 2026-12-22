## Purpose

Record which eligible partner instructed a customer and provide one traceable confirmation per relevant service.

## ADDED Requirements

### Requirement: Identify a relevant service
The system SHALL use agreed order-time facts to identify each instruction service once within its company.

#### Scenario: Relevant set component
- **WHEN** a set contains an instruction-relevant component and the same order event arrives twice
- **THEN** the component appears in the case and no duplicate service is created

#### Scenario: Excluded own purchase
- **WHEN** the agreed device own-purchase discount exclusion applies
- **THEN** no commission-relevant case or bonus handoff is produced

### Requirement: Assign only eligible partners
The system SHALL assign an eligible seller first and otherwise require an eligible replacement in the same company and Fachbereich.

#### Scenario: Seller eligible without crown
- **WHEN** 4C confirms the seller is entitled without a recent repetition
- **THEN** the case is assigned to the seller

#### Scenario: Seller ineligible
- **WHEN** the seller is not eligible
- **THEN** the case requires assignment and the seller's sales share remains unchanged

#### Scenario: Reassignment
- **WHEN** the former assignee submits a stale confirmation after a valid reassignment
- **THEN** the confirmation is rejected without changing the case, sending mail or releasing a bonus

#### Scenario: Foreign case
- **WHEN** a user requests another company's case or proof
- **THEN** the system returns 404 without exposing case or customer information

#### Scenario: Another partner of the same company
- **WHEN** an uninvolved partner requests case details, customer data or evidence directly by ID
- **THEN** the system returns 404 and reveals no data

### Requirement: Confirm and document instruction
The system SHALL require the assigned eligible instructor's confirmation with online or uploaded paper evidence and SHALL notify the customer after confirmation.

#### Scenario: Confirmation retried
- **WHEN** a valid confirmation is submitted twice for the same service
- **THEN** only one confirmation, one customer notification request and one logical handoff exist

#### Scenario: Missing evidence
- **WHEN** neither a completed online form nor valid paper proof exists
- **THEN** no confirmed service is handed off

#### Scenario: Mail delivery fails
- **WHEN** notification delivery fails after confirmation
- **THEN** the failure is visible for retry and the confirmation remains recorded

#### Scenario: Customer does not respond
- **WHEN** the instructor has confirmed with valid proof and the customer never acknowledges the email
- **THEN** the absence of customer acknowledgement does not block the handoff

### Requirement: Check eligibility before unsuccessful closure
The pilot SHALL reject explicit closure while any partner in the company qualifies for the area.

#### Scenario: An eligible substitute exists
- **WHEN** the seller is unavailable and another partner qualifies
- **THEN** closure fails with 409 and produces no outcome

### Requirement: Preserve a single result and correction
The pilot SHALL expose one durable original per company and service key, with at most one separate correction recording actor, reason and time. Only identical retries of the same action and actor may return the same event.

#### Scenario: Correction after either terminal outcome
- **WHEN** the company corrects a confirmed or unsuccessfully closed service at its current revision
- **THEN** the original remains visible alongside the correction and no new assignment or release is possible

#### Scenario: Concurrent corrections
- **WHEN** two different corrections race
- **THEN** one succeeds and the other returns 409

### Requirement: Assess and start stored test positions internally
The system SHALL scope a stored test line by company, order and position together. Preview SHALL
be read-only. Only a separately confirmed standalone customer line with quantity one, a positive
instruction flag, a matching company area and no own discount field SHALL start a test case.

#### Scenario: Explicit exclusion or ambiguous facts
- **WHEN** a line expressly excludes instruction or an own order carries a positive discount
- **THEN** it is excluded and no case is created
- **AND** otherwise missing facts, zero own discount, unknown standalone status and larger quantities remain unresolved

#### Scenario: Historical snapshot and isolation
- **WHEN** a catalog entry changes after a sale
- **THEN** the stored line's instruction requirement and area determine the assessment
- **AND** a mismatched tenant or order and position pair returns 404

#### Scenario: Parallel delivery and matching synthetic references
- **WHEN** two internal calls start the same eligible test position with the same numeric references as a synthetic case
- **THEN** they return one stored test case distinct from the synthetic case
- **AND** the handoff preserves positive references and a separate stored-test service key

### Requirement: Start instruction cases through the local order path
The test integration SHALL be disabled by default and SHALL run only in development or test mode.
It SHALL start cases transactionally when a new order is created through the partner portal, manual
company order or shop. It SHALL use only the order's stored facts and a server-side allowlist of
explicitly confirmed standalone test articles scoped by company and article ID. The relevance rules
for stored test positions SHALL also apply to this source. Existing orders SHALL remain untouched.

#### Scenario: Creation in each supported order path
- **WHEN** each of the three order paths creates a customer order containing a confirmed standalone test article with quantity one, a matching company area, an affirmative instruction flag and no own discount field
- **THEN** one test instruction case is recorded for each relevant position in the same transaction as the order
- **AND** no instruction bonus or instruction notification is produced

#### Scenario: Local test integration disabled or unknown relevance
- **WHEN** the local integration is disabled, the application runs in normal packaged mode or a position fails the agreed test criteria
- **THEN** ordinary order processing continues without automatically creating an instruction case
- **AND** an explicit negative instruction flag or a positive own-purchase discount is excluded, while a zero or missing own-purchase discount, unknown standalone status, missing snapshots and quantities greater than one remain unresolved

#### Scenario: Existing or rejected order
- **WHEN** an existing order changes status, a new order is rejected or the creation transaction rolls back after the case was recorded
- **THEN** no new instruction case or assignment history remains for that event

#### Scenario: Distinct sources and repeated delivery
- **WHEN** the same order-path test position is processed twice and its numeric references match those of either other test source
- **THEN** both order-path deliveries return the same case, distinct from the synthetic and stored test cases
- **AND** an existing assignment or terminal outcome stays intact and the handoff uses positive references and the `order-test:` service key

#### Scenario: Repeated shop submission or separate orders
- **WHEN** the shop submits the same valid checkout key concurrently within its lifetime
- **THEN** the committed order, cases and assignment history exist only once
- **AND** separate successful orders have separate case identities

#### Scenario: Where test article is confirmed
- **WHEN** an article is allowlisted for a different company or a requested order position belongs to a different tenant
- **THEN** no local case is derived from that foreign data

### Requirement: Automatically assign a replacement in the local order path
The local order integration SHALL prefer the eligible seller. Otherwise it SHALL select an eligible
replacement in the same company and Fachbereich by the fewest open assigned cases from the local
order source, then by the lowest partner ID. Eligibility and case load SHALL be determined under
lock using the current 4C rules and persisted assignments.

#### Scenario: Seller has precedence
- **WHEN** both seller and replacement are eligible and the replacement has fewer open local order cases
- **THEN** the seller is assigned

#### Scenario: Workload and tie-break
- **WHEN** an ineligible seller has several eligible replacements
- **THEN** the eligible replacement with the fewest assigned open local order cases across the company's Fachbereiche is selected, using the lowest partner ID for a tie
- **AND** synthetic cases, stored test cases, confirmed cases, closed cases and unassigned cases do not count toward that load
- **AND** a later assignment accounts for already persisted open local order assignments

#### Scenario: No eligible replacement or stale reassignment
- **WHEN** no replacement is eligible
- **THEN** the case remains `ZUTEILUNG_ERFORDERLICH` for assignment by the company and no automatically released outcome exists
- **AND** the company can still replace the assignee subject to revision and eligibility checks; after a valid change the previous assignee cannot confirm using the old revision

### Requirement: Company manages local order cases
In development and test mode the system SHALL let a company user list, inspect, assign, close and correct
the instruction cases of the own company that originate from the local order path. In normal packaged mode
these functions SHALL be unavailable. Company and actor SHALL come from the login only.

#### Scenario: List and detail
- **WHEN** a company user opens the instruction list and a case created by a local test order
- **THEN** the list shows order, article, Fachbereich, seller, assigned partner, status and creation time without customer data
- **AND** the detail adds the customer name and delivery address stored with the order, the assignment history, the current eligible candidates and any result and correction

#### Scenario: Other sources and tenants
- **WHEN** a company user reads or changes a case of another company, a synthetic case or a stored test case
- **THEN** the system returns 404 and changes nothing
- **AND** order data is only shown if position, order and company match together

#### Scenario: Access by a partner or in normal mode
- **WHEN** a partner user calls the company instruction functions
- **THEN** the system returns 403
- **AND** in normal packaged mode a company user receives 404

#### Scenario: Trigger disabled later
- **WHEN** the local order trigger is switched off after cases were created
- **THEN** the existing cases remain visible and editable in development and test mode

### Requirement: Company assignment with optional reason
The system SHALL store an optional reason of 3 to 500 characters with each manual assignment and SHALL
recheck revision, status and eligibility when saving.

#### Scenario: Manual replacement
- **WHEN** the company assigns another eligible partner at the current revision, with or without a reason
- **THEN** the same case shows the new partner and the history shows partner, time, actor and the reason if given
- **AND** automatic assignments are shown as automatic

#### Scenario: Stale or competing assignment
- **WHEN** two assignments are submitted with the same revision
- **THEN** one succeeds and the other returns 409 without a history entry

#### Scenario: Candidate lost eligibility
- **WHEN** a suggested candidate is no longer eligible at saving
- **THEN** the assignment is rejected and the case stays unchanged

### Requirement: Assigned partner accepts a local order case
In development and test mode the system SHALL let the currently assigned partner list and open the own local
order cases, accept them and optionally set an appointment. The partner SHALL come from the login only.

#### Scenario: Acceptance with appointment
- **WHEN** the assigned eligible partner accepts at the current revision with an appointment of today or later
- **THEN** partner and company see the case as scheduled and the revision changes
- **AND** the customer's phone number becomes visible to the partner

#### Scenario: Reassignment after acceptance
- **WHEN** the company assigns another partner after acceptance
- **THEN** the former partner receives 404 for case, confirmation and proof
- **AND** the new partner starts without an acceptance while the company still sees the former one in the history

#### Scenario: Read during a reassignment
- **WHEN** the former partner opens a case while the company reassigns it
- **THEN** the answer is either the complete state before the reassignment or 404, never a mix

#### Scenario: Not the assigned partner
- **WHEN** another partner, a company user or a partner in normal packaged mode calls the partner functions
- **THEN** the system returns 404, 403 and 404 respectively and reveals no data

### Requirement: Partner documents the instruction
The system SHALL store one immutable proof with the confirmation: an online form or an uploaded paper form,
always with the name of the performing person, the date and the explicit confirmation.

#### Scenario: Online form
- **WHEN** the assigned partner confirms an accepted case with name, date and the explicit confirmation
- **THEN** the case has a proof and the company sees person, date, note and time of confirmation

#### Scenario: Paper form
- **WHEN** the partner uploads a valid PDF, JPEG or PNG of at most 10 MiB
- **THEN** only the assigned partner and the own company can download it

#### Scenario: Invalid or incomplete input
- **WHEN** acceptance, name, valid date, explicit confirmation or the required valid file is missing
- **THEN** no confirmation and no proof are stored

#### Scenario: Repeated confirmation
- **WHEN** the identical confirmation is sent twice, also concurrently
- **THEN** one confirmation and one proof exist
- **AND** a different confirmation of the same case returns 409

### Requirement: Notify after confirmation
The system SHALL queue one e-mail to the end customer and one to the company in the same transaction as the
confirmation of a local order case and SHALL send them through the existing outbox with its test redirection and retries.

#### Scenario: Confirmed with a paper form
- **WHEN** the partner confirms with note and paper form
- **THEN** the end customer receives article, order number, date, performing person, partner, note, company contact and the form as attachment
- **AND** the company receives the same facts and the customer name without attachment

#### Scenario: Notice before confirming
- **WHEN** the partner opens the confirmation form
- **THEN** it states that note and paper form are sent to the end customer

#### Scenario: Queued mail in normal mode
- **WHEN** a database with waiting instruction mails is used in normal packaged mode
- **THEN** the rows stay unchanged and nothing is sent

#### Scenario: Delivery problem or missing address
- **WHEN** sending fails or the end customer has no valid address
- **THEN** the confirmation stays valid and the company sees the reason in the case
- **AND** the company can send again, also after adding an address, and concurrent requests queue the mail once

### Requirement: Correction notice to the end customer
After a correction the system SHALL inform the end customer if the first e-mail was already sent, and SHALL include
the reason only if the company chose so for this case.

#### Scenario: Corrected after sending
- **WHEN** the company corrects a confirmed case whose customer e-mail was sent
- **THEN** exactly one correction e-mail goes to the end customer, without the reason unless it was selected

#### Scenario: Corrected before sending
- **WHEN** the customer or company e-mail is still waiting, clearly failed or was skipped
- **THEN** it is stopped, no correction e-mail is sent and the case shows why

#### Scenario: Delivery unknown
- **WHEN** an attempt of the first customer e-mail ended without a clear answer and the company corrects the case
- **THEN** the first e-mail is not repeated and the correction e-mail is sent

### Requirement: Hand over finished results to the commission ledger
The system SHALL provide an internal query that returns every confirmed or unsuccessfully closed local order case of one company with its correction, in a fixed order. It SHALL include the day of the instruction from the proof. The consumer SHALL store company, service key and kind uniquely in the transaction of its own processing.

#### Scenario: Confirmed case
- **WHEN** the consumer fetches the results of a company
- **THEN** it receives performing partner, time of confirmation and, separately, the day the instruction took place

#### Scenario: Fetched twice or at the same time
- **WHEN** the same result is fetched repeatedly, also concurrently or after a crash before the consumer's commit
- **THEN** it is processed exactly once

#### Scenario: Correction
- **WHEN** a case is corrected before the consumer processed it
- **THEN** nothing is released
- **AND** if it was processed already, one counter entry refers to the original

#### Scenario: Closed without an eligible person
- **WHEN** a case was closed without an eligible person
- **THEN** the result has a reason, no performing partner and no day of instruction

#### Scenario: Company boundary and normal mode
- **WHEN** the results of one company are fetched
- **THEN** no case of another company, no open case and no other test source is included
- **AND** in normal packaged mode the query returns nothing
