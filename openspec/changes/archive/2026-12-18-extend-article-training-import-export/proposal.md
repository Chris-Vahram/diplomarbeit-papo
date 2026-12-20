## Why

Article classification for ownership and instruction is available in B1. The existing workbook format does not preserve those values. Chris approved optional round-trip columns on 18.12.2026.

## What Changes

- Add “Besitz qualifiziert” and “Einschulung erforderlich” to the article template and company export.
- Import the two independent values, accepting Offen, Ja and Nein. Missing cells or columns remain unclassified.
- Reject invalid values and qualification without an active company Fachbereich as a row error.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `data-import`: two optional article classification fields.
- `data-export`: preserve both article fields in Excel.

## Impact

Article import definition, workbook values and existing import/export tests. No schema change, no update of existing articles, no change to partner or customer import/export.
