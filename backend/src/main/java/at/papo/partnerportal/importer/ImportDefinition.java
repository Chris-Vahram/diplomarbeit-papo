package at.papo.partnerportal.importer;

import java.util.List;
import java.util.Map;

// One implementation per importable entity (Partner, Product). Shared parsing/
// mapping/report flow lives in ImportService; entity-specific validation,
// duplicate identification and persistence live here.
public interface ImportDefinition {

    List<ImportField> fields();

    default void prepare(List<Map<String, String>> mappedRows) {
    }

    // mappedValues: system field key -> raw file cell value (may be blank).
    List<String> validateRow(Map<String, String> mappedValues);

    default List<String> validatePreparedRow(Map<String, String> mappedValues) {
        return List.of();
    }

    // Value used for duplicate detection, both within the file and against the DB.
    String identifierValue(Map<String, String> mappedValues);

    boolean existsInDb(String identifierValue);

    // Key for duplicate detection inside the file; the article import uses its own canonical key.
    default String normalizedIdentifier(String identifierValue) {
        return identifierValue.toLowerCase();
    }

    default String existsMessage() {
        return "Existiert bereits.";
    }

    // Runs after all accepted rows were persisted, inside the commit transaction.
    default void afterPersist() {
    }

    void persist(Map<String, String> mappedValues);
}
