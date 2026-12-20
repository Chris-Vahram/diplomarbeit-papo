## Context

B1 stores two nullable booleans. Company article exports and templates use ProductImportDefinition fields and MasterDataExport values.

## Decisions

Append the two optional German columns to preserve earlier column positions. Blank and Offen map to null, Ja to true, Nein to false. Trim and compare case-insensitively. All other nonblank input becomes a row error. Ja for ownership requires an active company Fachbereich through the existing import validation and lock. The instruction flag alone has no ownership or assignment side effects. Export explicit Offen for null and text Ja/Nein for booleans. Existing files without the columns stay compatible. Import continues to insert new records and rejects existing article numbers.

## Migration Plan

No schema changes. Rolling back leaves stored attributes intact; old exports do not include the two columns.
