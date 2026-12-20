# shop-change-review Specification

## Purpose
TBD - created by archiving change add-shop-change-review. Update Purpose after archive.
## Requirements
### Requirement: Review requirement per change set
When the partner publishes the shop draft, the system SHALL compute the diff between draft and live snapshot. The publication SHALL go live directly only if the shop is released, not taken offline by the company, has no open submission, and every diff entry belongs to a permission point that the company allows without review. Otherwise the draft SHALL be submitted for review. A diff entry that belongs to no permission point SHALL require review.

#### Scenario: Free change goes live
- **WHEN** the partner of an online shop changes only points the company allows without review and publishes
- **THEN** the change goes live immediately and no review is created

#### Scenario: Mixed change waits as a whole
- **WHEN** the partner changes a freely allowed point and a point requiring review and publishes
- **THEN** nothing goes live, the whole draft is submitted and the live shop stays unchanged

#### Scenario: Unassigned field
- **WHEN** a diff entry concerns a field that is not assigned to any permission point
- **THEN** the publication is submitted for review

### Requirement: Full review for first release and after takedown
A shop that has never been released or that was taken offline by the company SHALL go online only by approval of a submission. Such a review SHALL cover the whole shop regardless of the permission points and SHALL be marked „Vollprüfung“.

#### Scenario: First release
- **WHEN** the partner of a never released shop clicks „Zur Prüfung einreichen“
- **THEN** a review marked „Vollprüfung“ is created and the shop stays offline until approval

#### Scenario: After takedown
- **WHEN** the partner of a shop taken offline by the company submits
- **THEN** the review is a „Vollprüfung“ and approval brings the shop online again and clears the takedown reason

### Requirement: Change list before submission
Before submitting, the builder SHALL show the list of changes compared to the live shop in plain German, grouped by page and design („Startseite: Begrüßungstext geändert“, „Neue Seite „Über uns““, „Design: Hauptfarbe geändert“). For a full review it SHALL state „Der ganze Shop wird geprüft.“

#### Scenario: Partner checks what is submitted
- **WHEN** the partner clicks „Zur Prüfung einreichen“ after changing the heading of the Startseite
- **THEN** a dialog lists „Startseite: Überschrift geändert“ and submits only after confirmation

### Requirement: Frozen submission and replacement
A submission SHALL be an immutable snapshot of the draft at submission time. The partner SHALL keep editing the draft. While a submission is open, every publication SHALL replace the open submission by a new one; the replaced submission SHALL be discarded. A shop SHALL have at most one open submission.

#### Scenario: Edit during review
- **WHEN** the partner edits the draft while a submission is open
- **THEN** the company still reviews the submitted snapshot

#### Scenario: Resubmit
- **WHEN** the partner publishes again while a submission is open
- **THEN** the open submission is replaced by the new snapshot and the company sees only the new one

#### Scenario: Free change during review
- **WHEN** a submission is open and the partner publishes a change that would otherwise go live directly
- **THEN** it becomes a new submission that replaces the open one

### Requirement: Withdrawal
The partner SHALL be able to withdraw an open submission („Einreichung zurückziehen“) after confirmation. The draft SHALL stay unchanged and the live shop SHALL stay as it is.

#### Scenario: Withdraw
- **WHEN** the partner withdraws the open submission
- **THEN** the company's queue no longer contains it and the partner can submit again later

### Requirement: Review queue and counters
The company SHALL see a page „Shop-Prüfungen“ listing all open submissions of its partners with partner, kind (Vollprüfung/Änderung), first submission time and working days waiting, oldest first. The company navigation and the partner management SHALL show the number of open reviews. Submissions of other companies SHALL never be visible.

#### Scenario: Counter
- **WHEN** three partners of the company have open submissions
- **THEN** the navigation entry „Shop-Prüfungen“ shows „3“

#### Scenario: Tenant isolation
- **WHEN** company A opens „Shop-Prüfungen“
- **THEN** no submission of a company-B partner is listed and its review id returns 404

### Requirement: Review view
The review view SHALL show one full-width preview rendered by the shop renderer with a switch between „Vorher“ (live snapshot) and „Nachher“ (submission) that keeps the current page and scroll position, and a switch between computer and phone width. A change list SHALL list all diff entries; selecting an entry SHALL open the page and scroll to and mark the changed section; removed sections SHALL be marked in „Vorher“. For a full review the view SHALL show only „Nachher“ and the list of all pages. If the company's shop settings changed after the submission, the view SHALL show „Shop-Anpassungsberechtigungen haben sich geändert.“

#### Scenario: Jump to change
- **WHEN** the company selects „Startseite: Bild ersetzt“ in the change list
- **THEN** the preview shows the Startseite and the changed section is scrolled into view and marked

#### Scenario: Switch keeps position
- **WHEN** the company switches from „Nachher“ to „Vorher“ halfway down „Über uns“
- **THEN** the preview shows „Über uns“ of the live snapshot at the same position

### Requirement: Approval and rejection
The company SHALL approve a submission („Freigeben“) or reject it („Ablehnen“) with a reason of 10–500 characters. Approval SHALL make the submission the live snapshot, keep the replaced live snapshot as previous snapshot and, for a full review, release the shop. Approval SHALL be refused while the legal release gate of `shop-legal` blocks the shop. Rejection SHALL discard the submission and leave the live shop and the draft unchanged. The partner SHALL see the reason and the change list of the rejected submission until the next submission.

#### Scenario: Approve change
- **WHEN** the company approves a change submission of an online shop
- **THEN** visitors see the submitted state and the previous live state becomes the previous snapshot

#### Scenario: Reject without reason
- **WHEN** the company rejects with a reason shorter than 10 characters
- **THEN** the system refuses the rejection

#### Scenario: Partner sees rejection
- **WHEN** a submission was rejected with „Bitte das Foto mit Personen entfernen.“
- **THEN** „Mein Webshop“ and the builder show „Abgelehnt“ with this reason and the rejected changes

### Requirement: Submission status for the partner
„Mein Webshop“ and the builder SHALL show whether a submission is open and since when („Eingereicht am 14.01.2027, 10:12“), and offer withdrawal. The builder's publish action SHALL be labelled „Zur Prüfung einreichen“ when the current draft requires review and „Shop veröffentlichen“ otherwise.

#### Scenario: Label follows the draft
- **WHEN** the partner of an online shop changes only freely allowed points
- **THEN** the publish action reads „Shop veröffentlichen“

### Requirement: Review audit log
The system SHALL record every submission, replacement, withdrawal, approval, rejection (with reason) and direct publication with shop, actor login name and time. The company SHALL see this history per shop in the „Webshop“ dialog. Entries SHALL NOT be editable or deletable.

#### Scenario: History after approval
- **WHEN** the company approves a submission
- **THEN** the shop history shows „Eingereicht“ by the partner login and „Freigegeben“ by the company login with their times
