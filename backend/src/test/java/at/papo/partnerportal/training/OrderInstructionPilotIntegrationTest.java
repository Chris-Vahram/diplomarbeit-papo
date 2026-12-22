package at.papo.partnerportal.training;

import at.papo.partnerportal.business.CompanyProfile;
import at.papo.partnerportal.business.BusinessTaxIdentifier;
import at.papo.partnerportal.business.BusinessTaxIdentifierType;
import at.papo.partnerportal.common.ApiException;
import at.papo.partnerportal.category.SpecialistArea;
import at.papo.partnerportal.common.Address;
import at.papo.partnerportal.customer.Kunde;
import at.papo.partnerportal.order.Order;
import at.papo.partnerportal.order.OrderItem;
import at.papo.partnerportal.order.OrderPurpose;
import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.product.Product;
import at.papo.partnerportal.product.ProductGroup;
import at.papo.partnerportal.support.TestCompanies;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@QuarkusTest
class OrderInstructionPilotIntegrationTest {
    @Inject CustomerInstructionService service;

    private String previousConfig;
    private long companyId;
    private long areaId;
    private long sellerId;
    private long replacementId;
    private long otherCandidateId;
    private long productId;
    private final List<Long> orderIds = new ArrayList<>();
    private final List<Long> customerIds = new ArrayList<>();

    @BeforeEach
    void setUp() {
        previousConfig = System.getProperty("papo.instruction.pilot.articles");
        System.clearProperty("papo.instruction.pilot.articles");
        QuarkusTransaction.requiringNew().run(() -> {
            CompanyProfile company = TestCompanies.one();
            companyId = company.id;
            SpecialistArea area = new SpecialistArea();
            area.company = company;
            area.code = "OI" + System.nanoTime() % 100_000_000;
            area.name = "Order Pilot " + area.code;
            area.normalizedName = area.name.toLowerCase(java.util.Locale.ROOT);
            area.persist();
            areaId = area.id;
            sellerId = partner(company).id;
            replacementId = partner(company).id;
            otherCandidateId = partner(company).id;
            Product product = new Product();
            product.company = company;
            product.name = "Order Pilot Artikel";
            product.setArticleNumber("OIP-" + System.nanoTime());
            product.setNetPriceAt(BigDecimal.TEN, BigDecimal.valueOf(20));
            product.productGroup = ProductGroup.A;
            product.specialistArea = area;
            product.requiresInstruction = true;
            product.qualifiesOwnership = true;
            product.persist();
            productId = product.id;
        });
    }

    @AfterEach
    void tearDown() {
        if (previousConfig == null) System.clearProperty("papo.instruction.pilot.articles");
        else System.setProperty("papo.instruction.pilot.articles", previousConfig);
        QuarkusTransaction.requiringNew().run(() -> {
            orderIds.forEach(id -> Order.deleteById(id));
            customerIds.forEach(id -> Kunde.deleteById(id));
            InstructionAssignment.delete("instruction.specialistArea.id", areaId);
            CustomerInstruction.delete("specialistArea.id", areaId);
            PartnerOwnership.delete("product.id", productId);
            PartnerTraining.delete("specialistArea.id", areaId);
            Product.deleteById(productId);
            SpecialistArea.deleteById(areaId);
            Partner.deleteById(sellerId);
            Partner.deleteById(replacementId);
            Partner.deleteById(otherCandidateId);
        });
    }

    @Test
    void gateIsOffByDefaultAndConfiguredOrderCaseReplaysWithOrderTestKey() {
        QuarkusTransaction.requiringNew().run(() -> {
            qualify(sellerId);
            qualify(replacementId);
        });
        Order order = order(1, true, null);
        start(order.id);
        assertEquals(0, CustomerInstruction.count("company.id = ?1", companyId));

        enable();
        start(order.id);
        CustomerInstruction created = CustomerInstruction.find("company.id = ?1", companyId).firstResult();
        assertEquals(order.id, created.orderReference);
        assertTrue(created.positionReference < 0);
        assertEquals(sellerId, created.assignedPartner.id);
        Order second = order(1, true, null);
        start(second.id);
        CustomerInstruction secondCase = CustomerInstruction.find("orderReference = ?1", second.id).firstResult();
        assertEquals(sellerId, secondCase.assignedPartner.id);
        var handoff = service.confirmPilot(companyId, created.id, created.revision, sellerId,
                "Testperson", "Testbeleg");
        assertEquals("order-test:" + order.id + ":" + order.items.getFirst().id, handoff.serviceKey());
        assertTrue(handoff.orderReference() > 0);
        assertTrue(handoff.positionReference() > 0);
        start(order.id);
        assertEquals(2, CustomerInstruction.count("specialistArea.id", areaId));
        assertEquals(1, InstructionAssignment.count("instruction.id", created.id));
    }

    @Test
    void onlyConfiguredConfirmedSingleCustomerArticleCreatesCase() {
        enable();
        Order mixed = order(2, true, null);
        Order irrelevant = order(1, false, null);
        Order ownDiscount = order(1, true, BigDecimal.ONE);
        Order zeroOwnDiscount = order(1, true, BigDecimal.ZERO);
        Order unknown = order(1, null, null);
        Order missingArea = order(1, true, null);
        Order unknownOwn = order(1, true, null);
        QuarkusTransaction.requiringNew().run(() -> {
            OrderItem.<OrderItem>findById(missingArea.items.getFirst().id).specialistArea = null;
            Order.<Order>findById(unknownOwn.id).purpose = OrderPurpose.OWN;
        });
        Order relevant = order(1, true, null);
        start(mixed.id);
        start(irrelevant.id);
        start(ownDiscount.id);
        start(zeroOwnDiscount.id);
        start(unknown.id);
        start(missingArea.id);
        start(unknownOwn.id);
        start(relevant.id);
        assertEquals(1, CustomerInstruction.count("company.id = ?1", companyId));
        CustomerInstruction instruction = CustomerInstruction.find("company.id = ?1", companyId).firstResult();
        assertEquals(relevant.id, instruction.orderReference);
        assertEquals(-relevant.items.getFirst().id, instruction.positionReference);
    }

    @Test
    void noEligibleCandidateLeavesCaseOpenAndReplayKeepsItOpen() {
        enable();
        Order first = order(1, true, null);
        start(first.id);
        CustomerInstruction firstCase = CustomerInstruction.find("orderReference = ?1", first.id).firstResult();
        assertNull(firstCase.assignedPartner);
        assertEquals(CustomerInstruction.Status.ZUTEILUNG_ERFORDERLICH, firstCase.status);
        start(first.id);
        assertNull(firstCase.assignedPartner);
        assertEquals(1, CustomerInstruction.count("orderReference = ?1", first.id));
        assertEquals(0, InstructionAssignment.count("instruction.id", firstCase.id));
    }

    @Test
    void eligibleReplacementUsesOpenOrderLoadAndManualReassignmentPersists() {
        enable();
        QuarkusTransaction.requiringNew().run(() -> {
            qualify(replacementId);
            qualify(otherCandidateId);
        });
        Order first = order(1, true, null);
        long lowerId = Math.min(replacementId, otherCandidateId);
        long higherId = Math.max(replacementId, otherCandidateId);
        long positionId = first.items.getFirst().id;
        // The two older test sources cannot contribute to the new order-case workload.
        service.startPilot(companyId, new CustomerInstructionService.PilotOrder(first.id, positionId,
                lowerId, areaId, 1, false, true, false)).orElseThrow();
        var stored = service.startStored(companyId, first.id, positionId, true).orElseThrow();
        service.replace(companyId, stored.caseId(), stored.revision(), lowerId, "Testfirma");
        start(first.id);
        CustomerInstruction instruction = CustomerInstruction.find("orderReference = ?1 and positionReference < 0", first.id).firstResult();
        assertEquals(lowerId, instruction.assignedPartner.id);
        Order second = order(1, true, null);
        start(second.id);
        CustomerInstruction secondCase = CustomerInstruction.find("orderReference = ?1", second.id).firstResult();
        assertEquals(higherId, secondCase.assignedPartner.id);
        Order third = order(1, true, null);
        start(third.id);
        CustomerInstruction thirdCase = CustomerInstruction.find("orderReference = ?1", third.id).firstResult();
        assertEquals(lowerId, thirdCase.assignedPartner.id);
        var reassigned = service.replace(companyId, thirdCase.id, thirdCase.revision, higherId, "Testfirma");
        assertEquals(higherId, reassigned.assignedPartnerId());
        assertEquals(2, InstructionAssignment.count("instruction.id", thirdCase.id));
        start(third.id);
        CustomerInstruction repeated = QuarkusTransaction.requiringNew().call(() -> CustomerInstruction.findById(thirdCase.id));
        assertEquals(higherId, repeated.assignedPartner.id);
        assertEquals(reassigned.revision(), repeated.revision);
        assertEquals(404, assertThrows(ApiException.class, () -> service.confirmPilot(companyId, thirdCase.id,
                thirdCase.revision, lowerId, "Testperson", "Testbeleg")).getStatus());
        QuarkusTransaction.requiringNew().run(() -> PartnerOwnership.update("reviewRequiredAt = ?1 where partner.id = ?2",
                Instant.now(), higherId));
        assertEquals(409, assertThrows(ApiException.class, () -> service.confirmPilot(companyId, thirdCase.id,
                reassigned.revision(), higherId, "Testperson", "Testbeleg")).getStatus());
        var handoff = service.confirmPilot(companyId, instruction.id, instruction.revision,
                instruction.assignedPartner.id, "Testperson", "Testbeleg");
        assertEquals(first.id, handoff.orderReference());
        assertEquals(instruction.positionReference * -1, handoff.positionReference());
        assertEquals("order-test:" + first.id + ":" + -instruction.positionReference, handoff.serviceKey());
        long foreignCompanyId = QuarkusTransaction.requiringNew().call(() -> TestCompanies.two().id);
        assertEquals(404, assertThrows(ApiException.class, () -> service.result(foreignCompanyId, instruction.id)).getStatus());
    }

    @Test
    void caseCreationRollsBackWithTheOrderTransaction() {
        enable();
        Order order = order(1, true, null);
        try {
            QuarkusTransaction.requiringNew().run(() -> {
                service.startOrderPilot(Order.findById(order.id));
                throw new IllegalStateException("rollback probe");
            });
        } catch (IllegalStateException expected) {
            assertEquals("rollback probe", expected.getMessage());
        }
        assertEquals(0, CustomerInstruction.count("orderReference = ?1", order.id));
    }

    @Test
    void syntheticStoredTestAndOrderSourcesKeepDistinctSignedKeys() {
        enable();
        Order order = order(1, true, null);
        long itemId = order.items.getFirst().id;
        var synthetic = service.startPilot(companyId, new CustomerInstructionService.PilotOrder(
                order.id, itemId, sellerId, areaId, 1, false, true, false)).orElseThrow();
        var stored = service.startStored(companyId, order.id, itemId, true).orElseThrow();
        QuarkusTransaction.requiringNew().run(() -> qualify(sellerId));
        start(order.id);
        CustomerInstruction orderCase = CustomerInstruction.<CustomerInstruction>find(
                "orderReference = ?1 and positionReference < 0", order.id).firstResult();
        assertEquals(order.id + ":" + itemId, synthetic.serviceKey());
        assertEquals("stored-test:" + order.id + ":" + itemId, stored.serviceKey());
        var orderHandoff = service.confirmPilot(companyId, orderCase.id, orderCase.revision, sellerId,
                "Testperson", "Testbeleg");
        assertEquals("order-test:" + order.id + ":" + itemId, orderHandoff.serviceKey());
        assertEquals(3, CustomerInstruction.count("company.id = ?1", companyId));
        assertEquals(3, List.of(synthetic.caseId(), stored.caseId(), orderCase.id).stream().distinct().count());
    }

    private Order order(int quantity, Boolean requires, BigDecimal ownDiscount) {
        return QuarkusTransaction.requiringNew().call(() -> {
            Partner seller = Partner.findById(sellerId);
            Kunde customer = new Kunde();
            customer.ownerPartner = seller;
            customer.lastName = "Pilot Test";
            customer.address = new Address("Teststraße 1", "4020", "Linz", "Österreich");
            customer.persist();
            customerIds.add(customer.id);
            Order order = new Order();
            order.partner = seller;
            order.kunde = customer;
            order.orderValue = BigDecimal.TEN;
            order.purpose = ownDiscount == null ? OrderPurpose.CUSTOMER : OrderPurpose.OWN;
            line(order, quantity, requires, ownDiscount);
            order.persist();
            orderIds.add(order.id);
            return order;
        });
    }

    private OrderItem line(Order order, int quantity, Boolean requires, BigDecimal ownDiscount) {
        OrderItem item = new OrderItem();
        item.order = order;
        item.product = Product.findById(productId);
        item.quantity = quantity;
        item.unitPriceSnapshot = BigDecimal.TEN;
        item.specialistArea = SpecialistArea.findById(areaId);
        item.requiresInstructionSnapshot = requires;
        item.ownDiscountPercent = ownDiscount;
        order.items.add(item);
        return item;
    }

    private void enable() { System.setProperty("papo.instruction.pilot.articles", companyId + ":" + productId); }

    private void start(long orderId) {
        QuarkusTransaction.requiringNew().run(() -> service.startOrderPilot(Order.findById(orderId)));
    }

    private static Partner partner(CompanyProfile company) {
        Partner partner = new Partner();
        partner.company = company;
        partner.partnerNumber = "OIP-" + System.nanoTime();
        partner.firstName = "Order";
        partner.lastName = "Pilot";
        partner.address = new Address("Teststraße 1", "4020", "Linz", "Österreich");
        partner.taxIdentifier = new BusinessTaxIdentifier("AT", BusinessTaxIdentifierType.VAT_ID, "ATU00000000");
        partner.commissionPercent = BigDecimal.ZERO;
        partner.persist();
        return partner;
    }

    private void qualify(long partnerId) {
        Partner partner = Partner.findById(partnerId);
        SpecialistArea area = SpecialistArea.findById(areaId);
        Product product = Product.findById(productId);
        PartnerTraining training = new PartnerTraining();
        training.company = partner.company;
        training.partner = partner;
        training.specialistArea = area;
        training.kind = PartnerTraining.Kind.GRUNDSCHULUNG;
        training.trainedOn = LocalDate.now(PartnerTrainingService.ZONE);
        training.createdBy = "test";
        training.persist();
        PartnerOwnership ownership = new PartnerOwnership();
        ownership.company = partner.company;
        ownership.partner = partner;
        ownership.specialistArea = area;
        ownership.product = product;
        ownership.since = LocalDate.now();
        ownership.proofReference = "Test";
        ownership.createdBy = "test";
        ownership.persist();
    }
}
