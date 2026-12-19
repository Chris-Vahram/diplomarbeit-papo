package at.papo.partnerportal.training;

import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

// Review fix: schema strategy "update" keeps the old CHECK constraint of an existing database; the
// startup migration rebuilds it so KEINE_BERECHTIGTE_PERSON can be stored.
@QuarkusTest
class InstructionStatusMigrationTest {

    @Inject
    EntityManager entityManager;

    @Inject
    InstructionStatusMigrationService migrationService;

    private String definition() {
        return QuarkusTransaction.requiringNew().call(() -> (String) entityManager.createNativeQuery(
                "select pg_get_constraintdef(oid) from pg_constraint where conname = ?1")
                .setParameter(1, InstructionStatusMigrationService.CONSTRAINT).getSingleResult());
    }

    @Test
    void oldStatusConstraintIsRebuiltWithTheNewStatus() {
        QuarkusTransaction.requiringNew().run(() -> {
            entityManager.createNativeQuery("ALTER TABLE customer_instruction DROP CONSTRAINT "
                    + InstructionStatusMigrationService.CONSTRAINT).executeUpdate();
            entityManager.createNativeQuery("ALTER TABLE customer_instruction ADD CONSTRAINT "
                    + InstructionStatusMigrationService.CONSTRAINT + " CHECK (status IN "
                    + "('ZUTEILUNG_ERFORDERLICH', 'ZUGETEILT', 'NACHWEIS_VORHANDEN'))").executeUpdate();
        });
        assertTrue(!definition().contains("KEINE_BERECHTIGTE_PERSON"));

        migrationService.migrate();
        assertTrue(definition().contains("KEINE_BERECHTIGTE_PERSON"));

        // Idempotent: a second start changes nothing.
        migrationService.migrate();
        assertTrue(definition().contains("KEINE_BERECHTIGTE_PERSON"));
    }
}
