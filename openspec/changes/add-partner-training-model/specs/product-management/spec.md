## ADDED Requirements

### Requirement: Qualifying goods flag
The company SHALL mark an article as qualifying goods for training entitlement ("Qualifizierende Ware"). The flag SHALL require a Fachbereich on the article; articles without the flag or with no stored value SHALL count as not qualifying.

#### Scenario: Mark article
- **WHEN** the company saves an article with Fachbereich "MF" and the flag set
- **THEN** the article is qualifying goods for "MF"

#### Scenario: Flag without Fachbereich
- **WHEN** the company saves an article with the flag but without Fachbereich
- **THEN** the save is rejected with "Qualifizierende Ware braucht einen Fachbereich."

#### Scenario: Remove Fachbereich from flagged article
- **WHEN** the company removes the Fachbereich from a flagged article without clearing the flag
- **THEN** the save is rejected and the article is unchanged
