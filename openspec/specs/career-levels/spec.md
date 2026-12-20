# career-levels Specification

## Purpose
Career levels per company with QP thresholds: every partner holds exactly one level, is promoted automatically by qualifying QP and can be changed manually by the company with reason and history.
## Requirements
### Requirement: Company defines career levels
The company SHALL define any number of career levels for its own company, each with rank, name and QP threshold. Rank 1 SHALL be the lowest level with threshold 0; thresholds SHALL strictly increase with rank. Names SHALL be unique per company (case-insensitive). Levels of another company SHALL be invisible and unchangeable.

#### Scenario: Create a level
- **WHEN** the company creates level rank 2 „Stufe 2“ with threshold 1000 while rank 1 has threshold 0
- **THEN** the level is stored for the company and listed in rank order

#### Scenario: Threshold not increasing
- **WHEN** the company saves rank 3 with a threshold lower than or equal to rank 2
- **THEN** the save is rejected with „Die QP-Grenze muss höher sein als bei der Stufe darunter.“

#### Scenario: Lowest level threshold fixed
- **WHEN** the company sets the threshold of rank 1 to a value other than 0
- **THEN** the save is rejected with „Die niedrigste Stufe beginnt immer bei 0 QP.“

#### Scenario: Delete a level in use
- **WHEN** the company deletes a level that a partner currently holds, or rank 1
- **THEN** the request is rejected with 409 and the level stays

#### Scenario: Foreign level
- **WHEN** a company user reads, edits or deletes a level of another company
- **THEN** the request returns 404 without change

#### Scenario: Partner role
- **WHEN** a partner calls a level management endpoint
- **THEN** access is denied

### Requirement: Rates per level and commission model
For each level and commission model the company SHALL store a sales rate and a training-bonus rate in percent (0–100, two decimals) and SHALL allow an optional own-discount rate in percent (0–100, two decimals). A missing sales or training-bonus rate SHALL count as 0 percent. A missing own-discount rate SHALL mean that the own discount follows the sales rate; the matrix SHALL show it as „wie Verkauf (<Satz> %)“. Changing a rate SHALL affect only movements and own-order lines booked afterwards.

#### Scenario: Set rates
- **WHEN** the company sets for level 1 and model VITALSTOFF sales rate 20.00 and training-bonus rate 10.00
- **THEN** both values are stored and shown in the rate matrix of level × model

#### Scenario: Rate out of range
- **WHEN** the company enters 101 or -1
- **THEN** the save is rejected with „Der Satz muss zwischen 0 und 100 % liegen.“

#### Scenario: Later rate change
- **WHEN** the company changes a rate after an order was booked
- **THEN** the movements of that order keep the rate and amount they were booked with

#### Scenario: Own discount follows sales rate
- **WHEN** the own-discount rate of a cell is empty and the company changes the sales rate from 20.00 to 22.00
- **THEN** the matrix shows „wie Verkauf (22,00 %)“ and new own orders use 22.00

#### Scenario: Reset override
- **WHEN** the company clears an entered own-discount rate
- **THEN** the cell follows the sales rate again

### Requirement: Partner holds exactly one current level
Every partner SHALL hold exactly one career level of its own company. New and imported partners SHALL start at rank 1; a level cannot be chosen when creating a partner. Every change of the level, including the first level of a new or imported partner, SHALL be stored with previous and new level, time, cause (`START`, `AUTO`, `MANUAL`, `MIGRATION`), acting user and, for manual changes, a reason. A company without any level (for example provisioned while the application runs) SHALL get rank 1 „Stufe 1“ at 0 QP when its first partner is created or imported.

#### Scenario: New partner starts at the lowest level
- **WHEN** the company creates a partner, even with a higher level in the request
- **THEN** the partner holds rank 1 and the history shows one entry with cause `START` and the acting user

#### Scenario: Company without levels
- **WHEN** a company that has no level yet creates its first partner
- **THEN** the company gets rank 1 „Stufe 1“ at 0 QP and the partner holds it

#### Scenario: Manual change with reason
- **WHEN** the company sets a partner to another level and enters a reason
- **THEN** the partner holds the new level and the history shows old level, new level, time, user and reason

#### Scenario: Manual change without reason
- **WHEN** the company changes the level without a reason
- **THEN** the request is rejected with „Bitte einen Grund angeben.“

### Requirement: Automatic promotion by QP
The system SHALL sum the QP of a partner's movements that belong to fulfilled orders or to no order (corrections). When the sum reaches the threshold of a higher level, the partner SHALL move to the highest reached level automatically. After a manual level change, only thresholds above the qualifying QP at the time of that change SHALL count, so a manual demotion is not undone by the next booking. The system SHALL never lower a level automatically. The evaluation SHALL run after an order of the partner becomes fulfilled and after each correction of the partner.

#### Scenario: Promotion on fulfilment
- **WHEN** a partner at rank 1 with 900 qualifying QP has an order with 150 QP set to fulfilled and rank 2 starts at 1000
- **THEN** the partner holds rank 2 and the history shows cause `AUTO`

#### Scenario: Submitted order does not promote
- **WHEN** the same order is only submitted or reviewed
- **THEN** the partner stays at rank 1

#### Scenario: Skipping a level
- **WHEN** the qualifying QP reach the thresholds of rank 2 and rank 3 at once
- **THEN** the partner moves directly to rank 3

#### Scenario: Negative correction does not demote
- **WHEN** a negative QP correction brings the sum below the current threshold
- **THEN** the partner keeps the current level

#### Scenario: Manual demotion holds
- **WHEN** a partner with 1200 qualifying QP is set manually from rank 2 (threshold 1000) to rank 1 and then earns 5 QP
- **THEN** the partner stays at rank 1, and moves up only when the sum reaches a threshold above 1200

#### Scenario: New level applies to new bookings
- **WHEN** a partner is promoted
- **THEN** orders booked before keep their rates, and the next order uses the rates of the new level

### Requirement: Partner sees own level and progress
A partner SHALL see its current level, its qualifying QP, the next level and the QP missing to it. A partner SHALL NOT see the levels or QP of other partners.

#### Scenario: Progress shown
- **WHEN** a partner at rank 1 with 900 qualifying QP opens the dashboard and rank 2 starts at 1000
- **THEN** it sees „Stufe 1“, 900 QP and „noch 100 QP bis Stufe 2“

#### Scenario: Highest level
- **WHEN** the partner holds the highest level
- **THEN** no next level is shown

### Requirement: Existing data migrated to levels
On startup every company without levels SHALL receive rank 1 „Stufe 1“ with threshold 0, and every partner without level SHALL be set to its company's rank 1 with cause `MIGRATION`. The migration SHALL be idempotent and SHALL create no rates.

#### Scenario: First start after deployment
- **WHEN** the application starts with two companies and their partners
- **THEN** each company has „Stufe 1“ and every partner holds it

#### Scenario: Second start
- **WHEN** the application starts again
- **THEN** no further level or history entry is created
