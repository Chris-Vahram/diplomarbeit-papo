## MODIFIED Requirements

### Requirement: Points and product group per article
Each article SHALL store PP (Provisionspunkte) and QP (Qualifikationspunkte) per piece as separate non-negative decimals with two decimal places, defaulting to 0, a required product group A, B, C, D or E, and an optional commission model. The company SHALL edit these values. A partner SHALL see PP and QP of its enabled articles; product group and commission model SHALL stay in the company area. The public shop catalogue SHALL show none of these values.

#### Scenario: Points stored separately
- **WHEN** the company saves an article with PP 12.50 and QP 10.00
- **THEN** the article shows PP 12.50 and QP 10.00 in the company area

#### Scenario: Negative points rejected
- **WHEN** the company saves PP -1
- **THEN** the save is rejected with "PP und QP dürfen nicht negativ sein."

#### Scenario: Invalid product group
- **WHEN** a request contains product group "F"
- **THEN** the save is rejected with "Bitte eine Produktgruppe von A bis E wählen."

#### Scenario: Partner sees points
- **WHEN** a partner loads its enabled articles
- **THEN** each article shows PP and QP, but no product group and no commission model

#### Scenario: Shop shows no points
- **WHEN** a visitor loads the public shop catalogue
- **THEN** the response and the view contain no PP, QP, product group or commission model
