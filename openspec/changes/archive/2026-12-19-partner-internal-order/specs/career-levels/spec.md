## MODIFIED Requirements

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
