# shop-settings Specification

## Purpose
TBD - created by archiving change add-shop-change-review. Update Purpose after archive.
## Requirements
### Requirement: Company shop settings page
The company SHALL have one page „Shop-Einstellungen“ whose settings apply equally to all partner shops of this company. Only the company SHALL read or change them; settings of other companies SHALL never be visible. Every change SHALL be recorded with actor and time.

#### Scenario: Partner cannot change settings
- **WHEN** a partner calls the shop settings endpoint
- **THEN** the system rejects the request with 403

### Requirement: Review reminders
The settings SHALL contain review reminders: on/off, the number of working days after which a reminder is sent (1–20), optionally a repetition every N working days (1–20), and 1–5 recipient e-mail addresses. Reminders SHALL be enabled by default after 3 working days without repetition once an address is entered; without address no reminder SHALL be sent and the page SHALL say so.

#### Scenario: Reminder disabled
- **WHEN** the company switches reminders off
- **THEN** no reminder mail is sent for any open review

#### Scenario: Invalid address
- **WHEN** the company enters „buero(at)firma.at“
- **THEN** the page shows „Bitte eine gültige E-Mail-Adresse eingeben.“ and nothing is saved

### Requirement: Working-day calendar
Working days SHALL be Monday to Friday excluding the Austrian public holidays: 1 January, 6 January, Easter Monday, 1 May, Ascension Day, Whit Monday, Corpus Christi, 15 August, 26 October, 1 November, 8 December, 25 and 26 December. Movable holidays SHALL be computed from the Easter date of the year.

#### Scenario: Holiday skipped
- **WHEN** a review was first submitted on Wednesday 23 December 2026 and the reminder is set to 3 working days
- **THEN** the reminder is due on Tuesday 29 December 2026

### Requirement: Reminder deadline and sending
The deadline SHALL count from the first submission of an open review cycle; replacing a submission SHALL NOT reset it. A cycle SHALL end with approval, rejection or withdrawal. Reminders SHALL be sent once per working day in the morning (Europe/Vienna) as one mail per company listing all overdue reviews with partner, kind and working days waiting, and a link to „Shop-Prüfungen“. With repetition, an overdue review SHALL be listed again every N working days until the cycle ends. Mail texts SHALL be German and SHALL NOT contain specification references.

#### Scenario: Replacement keeps deadline
- **WHEN** a partner first submitted on Monday and replaces the submission on Wednesday, with reminders after 3 working days
- **THEN** the review is listed in the reminder on Thursday

#### Scenario: One mail for several reviews
- **WHEN** two reviews of the same company are overdue on the same morning
- **THEN** one mail lists both
