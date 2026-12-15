## MODIFIED Requirements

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
