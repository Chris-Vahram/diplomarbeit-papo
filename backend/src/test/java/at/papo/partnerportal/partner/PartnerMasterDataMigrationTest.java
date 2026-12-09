package at.papo.partnerportal.partner;

import at.papo.partnerportal.customer.Kunde;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

// extend-partner-master-data D4 on a pre-change shape: name only, separate house numbers.
@QuarkusTest
class PartnerMasterDataMigrationTest {

    @Inject
    PartnerMasterDataMigrationService migrationService;

    @Inject
    EntityManager entityManager;

    @Test
    void namesBecomeCompanyAndLastNameAndAddressesAreJoined() {
        Long[] ids = QuarkusTransaction.requiringNew().call(() -> {
            entityManager.createNativeQuery("alter table partner add column if not exists housenumber varchar(255)").executeUpdate();
            entityManager.createNativeQuery("alter table kunde add column if not exists housenumber varchar(255)").executeUpdate();
            entityManager.createNativeQuery("alter table shop_customer_account add column if not exists housenumber varchar(255)").executeUpdate();
            Partner partner = Partner.find("partnerNumber", "P-1002").firstResult();
            Kunde kunde = new Kunde();
            kunde.ownerPartner = partner;
            kunde.lastName = "Migration Adresse";
            kunde.address = new at.papo.partnerportal.common.Address("x", "4020", "Linz", "Österreich");
            kunde.persistAndFlush();
            entityManager.createNativeQuery("update partner set last_name = null, first_name = null, street = 'Ringstraße',"
                    + " housenumber = '5' where id = ?1").setParameter(1, partner.id).executeUpdate();
            entityManager.createNativeQuery("update kunde set street = 'Lindengasse', housenumber = '8' where id = ?1")
                    .setParameter(1, kunde.id).executeUpdate();
            // Legacy street at the old 255 limit plus a house number must still be joined.
            entityManager.createNativeQuery("alter table shop_customer_account alter column street type varchar(255)")
                    .executeUpdate();
            return new Long[] { partner.id, kunde.id };
        });

        migrationService.migrate();
        migrationService.migrate();

        QuarkusTransaction.requiringNew().run(() -> {
            Partner partner = Partner.findById(ids[0]);
            assertEquals("Sanitär Bauer KG", partner.companyName);
            assertEquals("Sanitär Bauer KG", partner.lastName);
            assertNull(partner.firstName);
            assertEquals("Sanitär Bauer KG", partner.displayName());
            assertEquals("Ringstraße 5", partner.address.street);
            assertEquals("Lindengasse 8", Kunde.<Kunde>findById(ids[1]).address.street);
            assertEquals(0L, ((Number) entityManager.createNativeQuery(
                    "select count(*) from partner where housenumber is not null").getSingleResult()).longValue());
            entityManager.createNativeQuery("update partner set first_name = 'Maria', last_name = 'Bauer' where id = ?1")
                    .setParameter(1, ids[0]).executeUpdate();
            Kunde.deleteById(ids[1]);
            for (String table : new String[] { "partner", "kunde", "shop_customer_account" }) {
                entityManager.createNativeQuery("alter table " + table + " drop column housenumber").executeUpdate();
            }
        });
    }
}
