# customer-instruction Specification

## Purpose
Instruction cases of end customers (Einschulungsvorgang). So far this spec covers only how the company closes a case without an eligible person; the rest of the process is still a pilot.
## Requirements
### Requirement: Close a case without eligible person
The company SHALL be able to close an open instruction case of its own company (status `ZUTEILUNG_ERFORDERLICH` or `ZUGETEILT`, not yet confirmed) with the final status `KEINE_BERECHTIGTE_PERSON` and a reason of 3 to 500 characters. Closing SHALL record time and acting user, SHALL use the case revision like reassignment and confirmation, and SHALL produce exactly one handoff with company, service key, order and position reference, closing time and reason, but without a performing partner. A closed case SHALL accept no further assignment or confirmation. The seller's sales share SHALL stay unchanged.

#### Scenario: Close an unassignable case
- **WHEN** the company closes a case in `ZUTEILUNG_ERFORDERLICH` with reason „Kein berechtigter Partner im Fachbereich“
- **THEN** the case has status `KEINE_BERECHTIGTE_PERSON`, stores reason, time and user, and one handoff without performing partner exists

#### Scenario: Confirmed case cannot be closed
- **WHEN** the company tries to close a case in `NACHWEIS_VORHANDEN`
- **THEN** the request is rejected with 409 and the case is unchanged

#### Scenario: Closed case rejects confirmation
- **WHEN** a partner submits a confirmation for a closed case
- **THEN** the confirmation is rejected without changing the case, sending mail or producing a handoff

#### Scenario: Stale close
- **WHEN** the close request carries an older revision than the current case
- **THEN** it is rejected with 409 and the case is unchanged

#### Scenario: Repeated close
- **WHEN** the same close request at the original revision arrives twice
- **THEN** only one handoff exists

#### Scenario: Missing reason
- **WHEN** the company closes a case without reason
- **THEN** the request is rejected with „Bitte einen Grund angeben.“

#### Scenario: Foreign case
- **WHEN** a company user closes a case of another company
- **THEN** the request returns 404 without change
