## ADDED Requirements

### Requirement: Qualifying goods flag
The company SHALL be able to classify its own articles as qualifying goods for training entitlement ("Besitz qualifiziert"). The flag SHALL require a Fachbereich on the article; articles without the flag or with no stored value SHALL count as not qualifying.

#### Scenario: Mark article
- **WHEN** the company saves an article with Fachbereich "MF" and the flag set
- **THEN** the article is qualifying goods for "MF"

#### Scenario: Flag without Fachbereich
- **WHEN** the company saves an article with the flag but without Fachbereich
- **THEN** the save is rejected with "Qualifizierende Ware braucht einen Fachbereich."

#### Scenario: Remove Fachbereich from flagged article
- **WHEN** the company removes the Fachbereich from a flagged article without clearing the flag
- **THEN** the save is rejected and the article is unchanged

### Requirement: Independent instruction classification
The company SHALL maintain “Einschulung erforderlich” separately from “Besitz qualifiziert”. Unknown values SHALL remain distinguishable from explicit negative decisions.

#### Scenario: Independent values
- **WHEN** a company saves any of the four yes/no combinations on an article with a valid Fachbereich
- **THEN** both values are returned unchanged after reloading and no case, ownership or commission is created

#### Scenario: Unclassified article
- **WHEN** a legacy or newly imported article lacks both values and the company edits its description
- **THEN** both classifications remain open and ownership qualification is not granted

#### Scenario: Foreign article
- **WHEN** a company tries to classify another company's article
- **THEN** the request returns 404 and the article remains unchanged
