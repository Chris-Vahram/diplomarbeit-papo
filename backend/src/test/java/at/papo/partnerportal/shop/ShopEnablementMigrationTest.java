package at.papo.partnerportal.shop;

import at.papo.partnerportal.business.BusinessTaxIdentifier;
import at.papo.partnerportal.business.BusinessTaxIdentifierType;
import at.papo.partnerportal.common.Address;
import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.support.TestCompanies;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// add-shop-enablement Migration Plan: legacy shop rows count as enabled only if released.
@QuarkusTest
class ShopEnablementMigrationTest {

    @Inject
    ShopEnablementMigrationService migration;

    private long legacyShop(boolean released) {
        return QuarkusTransaction.requiringNew().call(() -> {
            Partner partner = new Partner();
            partner.company = TestCompanies.one();
            partner.partnerNumber = "MIG-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            partner.companyName = "Umstellung " + partner.partnerNumber;
            partner.commissionPercent = new BigDecimal("10.00");
            partner.address = new Address("Teststraße 1", "4020", "Linz", "Österreich");
            partner.taxIdentifier = new BusinessTaxIdentifier("AT", BusinessTaxIdentifierType.VAT_ID, "ATU12345675");
            partner.persist();
            PartnerShop shop = new PartnerShop();
            shop.partner = partner;
            shop.kennung = "umstellung-" + partner.partnerNumber.substring(4).toLowerCase();
            shop.createdAt = Instant.parse("2026-11-01T10:00:00Z");
            shop.releasedAt = released ? Instant.parse("2026-11-02T10:00:00Z") : null;
            shop.persist();
            return shop.id;
        });
    }

    private PartnerShop shop(long id) {
        return QuarkusTransaction.requiringNew().call(() -> PartnerShop.<PartnerShop>findById(id));
    }

    @Test
    void releasedLegacyShopStaysEnabledAndUnreleasedOneIsNotEnabled() {
        long released = legacyShop(true);
        long visitedOnly = legacyShop(false);
        assertFalse(shop(released).enabled());

        assertTrue(migration.migrate() >= 1);

        PartnerShop migrated = shop(released);
        assertTrue(migrated.enabled());
        assertEquals(migrated.createdAt, migrated.enabledAt);
        assertEquals("Umstellung", migrated.enabledBy);
        PartnerShop untouched = shop(visitedOnly);
        assertFalse(untouched.enabled());
        assertNull(untouched.enabledAt);

        // Idempotent: a second start changes nothing.
        assertEquals(0, migration.migrate());
    }
}
