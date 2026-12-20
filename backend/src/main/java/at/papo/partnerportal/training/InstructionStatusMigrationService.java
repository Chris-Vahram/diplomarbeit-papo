package at.papo.partnerportal.training;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;

import java.util.Arrays;
import java.util.stream.Collectors;

// Startup migration (add-career-levels-and-commission-ledger): Hibernate guards enum columns with a
// CHECK constraint listing the allowed values. Schema strategy "update" never changes an existing
// constraint, so the new status KEINE_BERECHTIGTE_PERSON would be rejected on a database created by
// an older version. The constraint is rebuilt from the enum; idempotent.
@ApplicationScoped
public class InstructionStatusMigrationService {

    static final String CONSTRAINT = "customer_instruction_status_check";

    @Inject
    EntityManager entityManager;

    @Transactional
    public void migrate() {
        String values = Arrays.stream(CustomerInstruction.Status.values())
                .map(status -> "'" + status.name() + "'")
                .collect(Collectors.joining(", "));
        entityManager.createNativeQuery("ALTER TABLE customer_instruction DROP CONSTRAINT IF EXISTS " + CONSTRAINT)
                .executeUpdate();
        entityManager.createNativeQuery("ALTER TABLE customer_instruction ADD CONSTRAINT " + CONSTRAINT
                + " CHECK (status IN (" + values + "))").executeUpdate();
    }
}
