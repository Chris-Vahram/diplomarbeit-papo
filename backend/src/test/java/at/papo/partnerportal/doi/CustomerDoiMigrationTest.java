package at.papo.partnerportal.doi;

import at.papo.partnerportal.common.Address;
import at.papo.partnerportal.customer.DoiStatus;
import at.papo.partnerportal.customer.Kunde;
import at.papo.partnerportal.customer.KundeOrigin;
import at.papo.partnerportal.partner.Partner;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// add-customer-double-opt-in D8/D12 on a database with pre-DOI customers: NOT NULL address columns
// are relaxed, portal customers become confirmed legacy customers, shop customers stay untouched.
@QuarkusTest
class CustomerDoiMigrationTest {

    @Inject
    CustomerDoiMigrationService migrationService;

    @Inject
    EntityManager entityManager;

    @Test
    void migratesLegacyPortalCustomersAndRelaxesAddressColumns() {
        long[] ids = QuarkusTransaction.requiringNew().call(() -> {
            Partner partner = Partner.find("partnerNumber", "PARTNER-DEMO").firstResult();
            Kunde portal = legacy(partner, KundeOrigin.PORTAL);
            Kunde shop = legacy(partner, KundeOrigin.SHOP);
            // Pre-DOI schema: address columns were NOT NULL.
            if (count("select count(*) from kunde where street is null") == 0) {
                entityManager.createNativeQuery("ALTER TABLE kunde ALTER COLUMN street SET NOT NULL").executeUpdate();
            }
            return new long[] {portal.id, shop.id};
        });
        try {
            migrationService.migrate();
            migrationService.migrate();

            QuarkusTransaction.requiringNew().run(() -> {
                Kunde portal = Kunde.findById(ids[0]);
                assertEquals(DoiStatus.BESTAETIGT, portal.doiStatus);
                assertTrue(portal.doiLegacy);
                Kunde shop = Kunde.findById(ids[1]);
                assertNull(shop.doiStatus);
                assertFalse(shop.doiLegacy);
                assertEquals(0, CustomerAuthorization.count("kundeId", ids[0]));
                for (String column : CustomerDoiMigrationService.ADDRESS_COLUMNS) {
                    assertEquals("YES", entityManager.createNativeQuery("select is_nullable from information_schema.columns "
                            + "where table_name = 'kunde' and column_name = ?1").setParameter(1, column)
                            .getSingleResult(), column);
                }
            });
        } finally {
            QuarkusTransaction.requiringNew().run(() -> Kunde.delete("id in ?1", java.util.List.of(ids[0], ids[1])));
        }
    }

    private Kunde legacy(Partner partner, KundeOrigin origin) {
        Kunde kunde = new Kunde();
        kunde.ownerPartner = partner;
        kunde.origin = origin;
        kunde.lastName = "Altbestand " + origin;
        kunde.address = new Address("Weg", "1", "4020", "Linz", "Österreich");
        kunde.persist();
        return kunde;
    }

    private long count(String sql) {
        return ((Number) entityManager.createNativeQuery(sql).getSingleResult()).longValue();
    }
}
