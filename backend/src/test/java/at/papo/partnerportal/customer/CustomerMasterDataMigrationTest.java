package at.papo.partnerportal.customer;

import at.papo.partnerportal.common.Address;
import at.papo.partnerportal.partner.Partner;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

// add-customer-master-data D7 on pre-change rows: no type, free-text countries.
@QuarkusTest
class CustomerMasterDataMigrationTest {

    @Inject
    CustomerMasterDataMigrationService migrationService;

    @Inject
    EntityManager entityManager;

    @Test
    void typesAndUnambiguousPortalCountriesAreMigratedOnce() {
        List<Long> ids = QuarkusTransaction.requiringNew().call(() -> {
            Partner partner = Partner.find("partnerNumber", "P-1002").firstResult();
            List<Long> created = new ArrayList<>();
            String[][] rows = { { " österreich", "PORTAL" }, { "Germany", "PORTAL" }, { "Ö", "PORTAL" },
                    { "Österreich", "SHOP" } };
            for (String[] row : rows) {
                Kunde kunde = new Kunde();
                kunde.ownerPartner = partner;
                kunde.lastName = "Migration " + row[0];
                kunde.origin = KundeOrigin.valueOf(row[1]);
                kunde.address = new Address("Weg 1", "4020", "Linz", row[0]);
                kunde.persistAndFlush();
                created.add(kunde.id);
            }
            entityManager.createNativeQuery("update kunde set customer_type = null where id in (?1, ?2, ?3, ?4)")
                    .setParameter(1, created.get(0)).setParameter(2, created.get(1))
                    .setParameter(3, created.get(2)).setParameter(4, created.get(3)).executeUpdate();
            return created;
        });

        migrationService.migrate();
        assertEquals(0, migrationService.migrate());

        QuarkusTransaction.requiringNew().run(() -> {
            List<String> countries = ids.stream().map(id -> Kunde.<Kunde>findById(id).address.country).toList();
            assertEquals(List.of("AT", "DE", "Ö", "Österreich"), countries);
            for (Long id : ids) {
                Kunde kunde = Kunde.findById(id);
                assertEquals(CustomerType.PRIVAT, kunde.customerType);
                assertNull(kunde.salutation);
                assertNull(kunde.phone);
                assertNull(kunde.language);
                assertNull(kunde.createdAt);
                kunde.delete();
            }
        });
    }
}
