# commission-models Specification

## Purpose
Company catalog of commission models (code, name, active) that articles reference, separate from the article category; the rate per career level and model is set by the company.
## Requirements
### Requirement: Company manages commission models
The company SHALL maintain a catalog of commission models (code, name, active, optional own-discount threshold in PP) for its own company, separate from article categories. Codes SHALL be unique per company. An inactive model SHALL NOT be newly assigned; existing assignments SHALL keep working. The own-discount threshold SHALL be empty (discount applies immediately) or a value ≥ 0 with two decimals, labelled „Eigenrabatt ab kumulierten PP“.

#### Scenario: Create model
- **WHEN** the company creates model code VITALSTOFF named „Vitalstoffe“
- **THEN** the model is listed and can be assigned to articles and rates

#### Scenario: Duplicate code
- **WHEN** the company creates a second model with the same code
- **THEN** the save is rejected with „Dieses Provisionsmodell gibt es schon.“

#### Scenario: Inactive model on a new assignment
- **WHEN** the company assigns an inactive model to an article
- **THEN** the save is rejected with „Dieses Provisionsmodell ist nicht aktiv.“

#### Scenario: Foreign model
- **WHEN** a company user reads, edits or assigns a model of another company
- **THEN** the request returns 404 or is rejected without change

#### Scenario: Set threshold
- **WHEN** the company sets threshold 15000 for model PHYSIOTRON
- **THEN** the model shows „Eigenrabatt ab 15.000 PP“ and own orders follow the threshold

#### Scenario: Negative threshold
- **WHEN** the company enters -1
- **THEN** the save is rejected with „Die Schwelle darf nicht negativ sein.“

### Requirement: Article references a commission model
Each article SHALL reference at most one commission model of its company. An article without a model („keines“) SHALL earn no commission; its PP and QP SHALL still be booked.

#### Scenario: Assign model
- **WHEN** the company saves an article with model VITALSTOFF
- **THEN** the article shows „Provisionsmodell: Vitalstoffe“ in the company area

#### Scenario: Article without model
- **WHEN** an order contains an article without model with PP 10 and QP 5
- **THEN** its movement has PP 10, QP 5, rate 0 and amount 0.00
