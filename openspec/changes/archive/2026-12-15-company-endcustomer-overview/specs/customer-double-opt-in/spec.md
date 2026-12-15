## MODIFIED Requirements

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
