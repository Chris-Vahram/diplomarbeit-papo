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

// add-customer-master-data D7 on pre-change rows: no type, free-text countries; shop rows and
// shop accounts too since snapshot-order-addresses D6.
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
                    { "Deutschland", "SHOP" } };
            for (String[] row : rows) {
                Kunde kunde = new Kunde();
                kunde.ownerPartner = partner;
                kunde.lastName = "Migration " + row[0];
                kunde.origin = KundeOrigin.valueOf(row[1]);
                kunde.address = new Address("Weg 1", "4020", "Linz", row[0]);
                if ("SHOP".equals(row[1])) {
                    kunde.deliveryAddress = new Address("Weg 2", "80331", "München", "germany");
                }
                kunde.persistAndFlush();
                created.add(kunde.id);
            }
            entityManager.createNativeQuery("update kunde set customer_type = null where id in (?1, ?2, ?3, ?4)")
                    .setParameter(1, created.get(0)).setParameter(2, created.get(1))
                    .setParameter(3, created.get(2)).setParameter(4, created.get(3)).executeUpdate();
            at.papo.partnerportal.shop.ShopCustomerAccount account = new at.papo.partnerportal.shop.ShopCustomerAccount();
            account.subject = "migration-" + java.util.UUID.randomUUID();
            account.country = " Österreich";
            account.createdAt = java.time.Instant.now();
            account.updatedAt = account.createdAt;
            account.persistAndFlush();
            created.add(account.id);
            return created;
        });

        migrationService.migrate();
        assertEquals(0, migrationService.migrate());

        QuarkusTransaction.requiringNew().run(() -> {
            List<String> countries = ids.subList(0, 4).stream().map(id -> Kunde.<Kunde>findById(id).address.country).toList();
            assertEquals(List.of("AT", "DE", "Ö", "DE"), countries);
            assertEquals("DE", Kunde.<Kunde>findById(ids.get(3)).deliveryAddress.country);
            at.papo.partnerportal.shop.ShopCustomerAccount account =
                    at.papo.partnerportal.shop.ShopCustomerAccount.findById(ids.get(4));
            assertEquals("AT", account.country);
            account.delete();
            for (Long id : ids.subList(0, 4)) {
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
