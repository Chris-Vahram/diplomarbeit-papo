package at.papo.partnerportal.career;

import at.papo.partnerportal.business.BusinessTaxIdentifier;
import at.papo.partnerportal.business.BusinessTaxIdentifierType;
import at.papo.partnerportal.business.CompanyProfile;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

// Review fix: a company provisioned while the application runs (deploy/tenancy/provision-company.sql)
// has no level until the next start; the first partner write creates "Stufe 1" on demand.
@QuarkusTest
class CareerLevelProvisioningTest {

    @Test
    void companyWithoutLevelGetsStufeOneOnDemand() {
        long companyId = QuarkusTransaction.requiringNew().call(() -> {
            CompanyProfile company = new CompanyProfile();
            company.businessName = "Neu bereitgestellte Firma";
            company.taxIdentifier = new BusinessTaxIdentifier("AT", BusinessTaxIdentifierType.VAT_ID, "ATU77777777");
            company.persist();
            return company.id;
        });
        try {
            long first = QuarkusTransaction.requiringNew().call(() -> {
                CareerLevel level = CareerService.lowest(CompanyProfile.findById(companyId));
                assertEquals(1, level.rank);
                assertEquals("Stufe 1", level.name);
                assertEquals(0, BigDecimal.ZERO.compareTo(level.qpThreshold));
                return level.id;
            });
            long second = QuarkusTransaction.requiringNew().call(() ->
                    CareerService.lowest(CompanyProfile.findById(companyId)).id);
            assertEquals(first, second);
            assertEquals(1L, QuarkusTransaction.requiringNew().call(() ->
                    CareerLevel.count("company.id", companyId)));
        } finally {
            QuarkusTransaction.requiringNew().run(() -> {
                CareerLevel.delete("company.id", companyId);
                CompanyProfile.deleteById(companyId);
            });
        }
    }
}
