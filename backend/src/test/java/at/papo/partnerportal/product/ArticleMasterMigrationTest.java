package at.papo.partnerportal.product;

import at.papo.partnerportal.common.Address;
import at.papo.partnerportal.customer.Kunde;
import at.papo.partnerportal.order.Order;
import at.papo.partnerportal.order.OrderItem;
import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.support.TestCompanies;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

// extend-article-master D9: gross prices stay exact, net gets four decimals, older-version gross
// edits are reconciled, placeholder numbers use the full id, legacy order lines stay untouched.
@QuarkusTest
class ArticleMasterMigrationTest {

    @Inject
    ArticleMasterMigrationService migrationService;

    private static Product legacy(String name, String gross) {
        Product product = new Product();
        product.company = TestCompanies.one();
        product.name = name;
        product.price = new BigDecimal(gross);
        product.taxRatePercent = new BigDecimal("20.00");
        product.persist();
        return product;
    }

    @Test
    void fillsNetNumbersAndDefaultsAndReconcilesWithoutTouchingOrders() {
        Long[] ids = QuarkusTransaction.requiringNew().call(() -> {
            Product even = legacy("Migration 12.00", "12.00");
            Product odd = legacy("Migration 12.99", "12.99");
            Product edited = legacy("Migration Rollback", "24.00");
            edited.netPriceAt = new BigDecimal("10.0000");
            edited.setArticleNumber("MIG-EDIT");
            Partner partner = Partner.find("partnerNumber", "PARTNER-DEMO").firstResult();
            Kunde kunde = new Kunde();
            kunde.ownerPartner = partner;
            kunde.lastName = "Migration Artikelstamm";
            kunde.address = new Address("Teststr.", "1", "4020", "Linz", "Österreich");
            kunde.persist();
            Order order = new Order();
            order.partner = partner;
            order.kunde = kunde;
            OrderItem item = new OrderItem();
            item.order = order;
            item.product = odd;
            item.quantity = 3;
            item.unitPriceSnapshot = new BigDecimal("12.99");
            item.taxRatePercentSnapshot = new BigDecimal("20.00");
            order.items.add(item);
            order.applyTotalsFromItems();
            order.persist();
            return new Long[] { even.id, odd.id, edited.id, order.id, item.id };
        });

        migrationService.migrate();
        migrationService.migrate();

        QuarkusTransaction.requiringNew().run(() -> {
            Product even = Product.findById(ids[0]);
            assertEquals(new BigDecimal("10.0000"), even.netPriceAt);
            assertEquals(new BigDecimal("12.00"), even.price);
            assertEquals("PAPO-" + ids[0], even.articleNumber);
            assertEquals(new BigDecimal("0.00"), even.pp);
            assertEquals(new BigDecimal("0.00"), even.qp);
            assertEquals(ProductGroup.E, even.productGroup);
            Product odd = Product.findById(ids[1]);
            assertEquals(new BigDecimal("10.8250"), odd.netPriceAt);
            assertEquals(new BigDecimal("12.99"), odd.price);
            Product edited = Product.findById(ids[2]);
            assertEquals(new BigDecimal("20.0000"), edited.netPriceAt);
            assertEquals(new BigDecimal("24.00"), edited.price);
            assertEquals("MIG-EDIT", edited.articleNumber);
            Order order = Order.findById(ids[3]);
            assertEquals(new BigDecimal("38.97"), order.orderValue);
            assertEquals(new BigDecimal("32.48"), order.netValue);
            OrderItem item = OrderItem.findById(ids[4]);
            assertNull(item.unitNetSnapshot);
            assertNull(item.ppSnapshot);
            Kunde kunde = order.kunde;
            order.delete();
            kunde.delete();
            Product.deleteById(ids[0]);
            Product.deleteById(ids[1]);
            Product.deleteById(ids[2]);
        });
    }
}
