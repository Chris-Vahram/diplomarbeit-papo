package at.papo.partnerportal.training;

import at.papo.partnerportal.business.BusinessTaxIdentifier;
import at.papo.partnerportal.business.BusinessTaxIdentifierType;
import at.papo.partnerportal.business.CompanyProfile;
import at.papo.partnerportal.category.SpecialistArea;
import at.papo.partnerportal.customer.CustomerType;
import at.papo.partnerportal.customer.Kunde;
import at.papo.partnerportal.common.Address;
import at.papo.partnerportal.common.ApiException;
import at.papo.partnerportal.order.Order;
import at.papo.partnerportal.order.OrderItem;
import at.papo.partnerportal.order.OrderPurpose;
import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.product.Product;
import at.papo.partnerportal.product.ProductGroup;
import at.papo.partnerportal.support.TestCompanies;
import at.papo.partnerportal.training.CustomerInstruction.Status;
import at.papo.partnerportal.training.CustomerInstructionService.PilotOrder;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@QuarkusTest
class CustomerInstructionServiceTest {

    @Inject CustomerInstructionService service;
    private long company;
    private long foreignCompany;
    private long area;
    private long seller;
    private long replacement;
    private long other;
    private long foreignPartner;
    private long product;
    private long storedOrder;
    private long storedPosition;
    private final List<Long> storedOrders = new java.util.ArrayList<>();
    private final List<Long> storedCustomers = new java.util.ArrayList<>();

    @BeforeEach
    void prepare() {
        QuarkusTransaction.requiringNew().run(() -> {
            CompanyProfile own = TestCompanies.one();
            CompanyProfile foreign = TestCompanies.two();
            company = own.id;
            foreignCompany = foreign.id;
            SpecialistArea specialistArea = new SpecialistArea();
            specialistArea.company = own;
            specialistArea.code = "I" + System.nanoTime() % 100_000_000;
            specialistArea.name = "Einschulung " + specialistArea.code;
            specialistArea.normalizedName = specialistArea.name.toLowerCase(java.util.Locale.ROOT);
            specialistArea.persist();
            area = specialistArea.id;
            seller = partner(own, "Verkauf").id;
            Partner second = partner(own, "Ersatz");
            replacement = second.id;
            Partner third = partner(own, "Weiterer");
            other = third.id;
            foreignPartner = partner(foreign, "Fremd").id;
            Product article = new Product();
            article.company = own;
            article.name = "Einschulungstest";
            article.setArticleNumber("INST-" + System.nanoTime());
            article.setNetPriceAt(BigDecimal.TEN, BigDecimal.valueOf(20));
            article.productGroup = ProductGroup.A;
            article.specialistArea = specialistArea;
            article.qualifiesOwnership = true;
            article.persist();
            product = article.id;
            qualify(second, specialistArea, article);
            qualify(third, specialistArea, article);
        });
    }

    @AfterEach
    void cleanup() {
        QuarkusTransaction.requiringNew().run(() -> {
            InstructionAssignment.delete("instruction.seller.id", replacement);
            CustomerInstruction.delete("seller.id", replacement);
            InstructionAssignment.delete("instruction.seller.id", seller);
            CustomerInstruction.delete("seller.id", seller);
            PartnerOwnership.delete("product.id", product);
            PartnerTraining.delete("specialistArea.id", area);
            storedOrders.forEach(id -> Order.deleteById(id));
            storedCustomers.forEach(id -> Kunde.deleteById(id));
            Product.deleteById(product);
            SpecialistArea.deleteById(area);
            List.of(seller, replacement, other, foreignPartner).forEach(id -> Partner.deleteById(id));
        });
    }

    @Test
    void eligibleSellerAndRepeatedEventCreateOneCaseAndAssignment() {
        QuarkusTransaction.requiringNew().run(() -> qualify(Partner.findById(seller),
                SpecialistArea.findById(area), Product.findById(product)));
        var first = service.startPilot(company, order()).orElseThrow();
        assertEquals(Status.ZUGETEILT, first.status());
        assertEquals(seller, first.assignedPartnerId());
        var again = service.startPilot(company, order()).orElseThrow();
        assertEquals(first, again);
        assertEquals(1, countAssignments(first.caseId()));
        assertEquals(first, service.checkCurrentAssignment(company, first.caseId(), first.revision(), seller));
    }

    @Test
    void replacementKeepsIdentityAndRejectsStaleOrForeignAccess() {
        var open = service.startPilot(company, order()).orElseThrow();
        assertEquals(Status.ZUTEILUNG_ERFORDERLICH, open.status());
        assertNull(open.assignedPartnerId());
        status(400, () -> service.replace(company, open.caseId(), open.revision(), seller, "tester"));
        status(404, () -> service.replace(company, open.caseId(), open.revision(), foreignPartner, "tester"));
        status(404, () -> service.replace(foreignCompany, open.caseId(), open.revision(), foreignPartner, "tester"));
        status(400, () -> service.replace(company, open.caseId(), open.revision(), replacement, "test" + (char) 0));
        var assigned = service.replace(company, open.caseId(), open.revision(), replacement, "tester");
        var replaced = service.replace(company, assigned.caseId(), assigned.revision(), other, "tester");
        assertEquals(open.caseId(), replaced.caseId());
        assertEquals(open.serviceKey(), replaced.serviceKey());
        assertEquals(seller, replaced.sellerId());
        assertEquals(other, replaced.assignedPartnerId());
        assertTrue(replaced.revision() > assigned.revision());
        status(404, () -> service.checkCurrentAssignment(company, replaced.caseId(), assigned.revision(), replacement));
        status(409, () -> service.checkCurrentAssignment(company, replaced.caseId(), assigned.revision(), other));
        status(404, () -> service.checkCurrentAssignment(foreignCompany, replaced.caseId(), replaced.revision(), other));
        assertEquals(2, countAssignments(open.caseId()));
        assertEquals(replaced, service.startPilot(company, order()).orElseThrow());
        QuarkusTransaction.requiringNew().run(() -> PartnerOwnership.update("reviewRequiredAt = ?1 where partner.id = ?2", java.time.Instant.now(), other));
        status(409, () -> service.checkCurrentAssignment(company, replaced.caseId(), replaced.revision(), other));
        status(409, () -> service.confirmPilot(company, replaced.caseId(), replaced.revision(), other, "Testperson", "Testbeleg"));
        status(404, () -> service.confirmPilot(foreignCompany, replaced.caseId(), replaced.revision(), other, "Testperson", "Testbeleg"));
        assertEquals(Status.ZUGETEILT, service.startPilot(company, order()).orElseThrow().status());
    }

    @Test
    void syntheticConfirmationIsIdempotentAndCannotBeReassigned() throws Exception {
        var open = service.startPilot(company, order()).orElseThrow();
        var assigned = service.replace(company, open.caseId(), open.revision(), replacement, "bearbeiter");
        var replaced = service.replace(company, open.caseId(), assigned.revision(), other, "bearbeiter");
        status(404, () -> service.confirmPilot(company, open.caseId(), assigned.revision(), replacement, "Testperson", "Testbeleg"));
        status(409, () -> service.confirmPilot(company, open.caseId(), assigned.revision(), other, "Testperson", "Testbeleg"));
        status(400, () -> service.confirmPilot(company, open.caseId(), replaced.revision(), other, "Testperson", " "));
        var barrier = new CyclicBarrier(2);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var a = executor.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                return service.confirmPilot(company, open.caseId(), replaced.revision(), other, "Testperson", "Testbeleg");
            });
            var b = executor.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                return service.confirmPilot(company, open.caseId(), replaced.revision(), other, "Testperson", "Testbeleg");
            });
            var result = a.get(20, TimeUnit.SECONDS);
            assertEquals(result, b.get(20, TimeUnit.SECONDS));
            assertEquals(other, result.performingPartnerId());
            assertEquals(open.serviceKey(), result.serviceKey());
            var confirmed = service.startPilot(company, order()).orElseThrow();
            assertEquals(Status.NACHWEIS_VORHANDEN, confirmed.status());
            status(409, () -> service.replace(company, open.caseId(), confirmed.revision(), replacement, "bearbeiter"));
            status(409, () -> service.confirmPilot(company, open.caseId(), replaced.revision(), other, "Testperson", "Anderer Beleg"));
            assertEquals(2, countAssignments(open.caseId()));
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void replacementVersusConfirmationFromSameRevisionHasOneWinner() throws Exception {
        var open = service.startPilot(company, order()).orElseThrow();
        var assigned = service.replace(company, open.caseId(), open.revision(), replacement, "bearbeiter");
        var barrier = new CyclicBarrier(2);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var confirm = executor.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                try {
                    service.confirmPilot(company, assigned.caseId(), assigned.revision(), replacement, "Testperson", "Testbeleg");
                    return 200;
                } catch (ApiException exception) {
                    return exception.getStatus();
                }
            });
            var replace = executor.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                return replaceStatus(assigned, other);
            });
            int confirmationStatus = confirm.get(20, TimeUnit.SECONDS);
            int replacementStatus = replace.get(20, TimeUnit.SECONDS);
            assertTrue(confirmationStatus == 200 && replacementStatus == 409
                    || confirmationStatus == 404 && replacementStatus == 200);
            var result = service.startPilot(company, order()).orElseThrow();
            assertEquals(confirmationStatus == 200 ? replacement : other, result.assignedPartnerId());
            assertEquals(confirmationStatus == 200 ? Status.NACHWEIS_VORHANDEN : Status.ZUGETEILT, result.status());
        } finally {
            executor.shutdownNow();
        }
    }

    // customer-instruction "Close a case without eligible person" (D13).
    @Test
    void openCaseClosesWithoutEligiblePersonOnceAndStaysClosed() {
        var open = service.startPilot(company, order()).orElseThrow();
        assertEquals(Status.ZUTEILUNG_ERFORDERLICH, open.status());
        String reason = "Kein berechtigter Partner im Fachbereich";
        status(400, () -> service.closeWithoutEligiblePerson(company, open.caseId(), open.revision(), " ", "company-demo"));
        status(404, () -> service.closeWithoutEligiblePerson(foreignCompany, open.caseId(), open.revision(), reason,
                "company-demo"));
        status(409, () -> service.closeWithoutEligiblePerson(company, open.caseId(), open.revision() + 1, reason,
                "company-demo"));

        assertTrue(service.result(company, open.caseId()).isEmpty());
        status(409, () -> service.correctPilot(company, open.caseId(), open.revision(), "Zu früh", "tester"));
        status(409, () -> service.closeWithoutEligiblePerson(company, open.caseId(), open.revision(), reason,
                "company-demo"));
        suspendOwnerships();
        var handoff = service.closeWithoutEligiblePerson(company, open.caseId(), open.revision(), reason, "company-demo");
        assertNull(handoff.performingPartnerId());
        assertEquals(CustomerInstructionService.Outcome.KEINE_BERECHTIGTE_PERSON, handoff.outcome());
        assertEquals(reason, handoff.reason());
        assertEquals(Status.KEINE_BERECHTIGTE_PERSON, handoff.proofStatus());
        assertTrue(handoff.completedAt() != null);
        // The same request again yields the same single handoff.
        assertEquals(handoff, service.closeWithoutEligiblePerson(company, open.caseId(), open.revision(), reason,
                "company-demo"));
        status(409, () -> service.closeWithoutEligiblePerson(company, open.caseId(), open.revision(), reason, "other"));
        long revision = QuarkusTransaction.requiringNew().call(() -> {
            CustomerInstruction stored = CustomerInstruction.findById(open.caseId());
            assertEquals("company-demo", stored.closedBy);
            assertEquals(reason, stored.closeReason);
            return stored.revision;
        });
        status(409, () -> service.closeWithoutEligiblePerson(company, open.caseId(), revision, "Anderer Grund",
                "company-demo"));
        status(409, () -> service.replace(company, open.caseId(), revision, other, "company-demo"));
        var correction = service.correctPilot(company, open.caseId(), revision, "Suche fehlerhaft", "tester");
        var result = service.result(company, open.caseId()).orElseThrow();
        assertEquals(handoff, result.original());
        assertEquals(correction, result.correction());
        status(409, () -> service.closeWithoutEligiblePerson(company, open.caseId(), open.revision(), reason,
                "company-demo"));
        long current = service.startPilot(company, order()).orElseThrow().revision();
        status(409, () -> service.replace(company, open.caseId(), current, replacement, "tester"));
    }

    private void suspendOwnerships() {
        QuarkusTransaction.requiringNew().run(() -> PartnerOwnership.update(
                "reviewRequiredAt = ?1 where product.id = ?2", java.time.Instant.now(), product));
    }

    @Test
    void assignedSellerMustLoseEligibilityBeforeClosure() {
        suspendOwnerships();
        QuarkusTransaction.requiringNew().run(() -> qualify(Partner.findById(seller),
                SpecialistArea.findById(area), Product.findById(product)));
        var assigned = service.startPilot(company, order()).orElseThrow();
        assertEquals(Status.ZUGETEILT, assigned.status());
        status(409, () -> service.closeWithoutEligiblePerson(company, assigned.caseId(), assigned.revision(),
                "Partner nicht erreichbar", "company-demo"));
        suspendOwnerships();
        service.closeWithoutEligiblePerson(company, assigned.caseId(), assigned.revision(), "Berechtigung entzogen",
                "company-demo");
        long revision = QuarkusTransaction.requiringNew().call(() ->
                CustomerInstruction.<CustomerInstruction>findById(assigned.caseId()).revision);
        status(409, () -> service.confirmPilot(company, assigned.caseId(), revision, seller, "Testperson", "Testbeleg"));
        QuarkusTransaction.requiringNew().run(() -> assertNull(
                CustomerInstruction.<CustomerInstruction>findById(assigned.caseId()).confirmedAt));
    }

    @Test
    void confirmedCaseCannotBeClosed() {
        QuarkusTransaction.requiringNew().run(() -> qualify(Partner.findById(seller),
                SpecialistArea.findById(area), Product.findById(product)));
        var assigned = service.startPilot(company, order()).orElseThrow();
        var done = service.confirmPilot(company, assigned.caseId(), assigned.revision(), seller, "Testperson", "Testbeleg");
        assertEquals(CustomerInstructionService.Outcome.DURCHGEFUEHRT, done.outcome());
        long revision = QuarkusTransaction.requiringNew().call(() ->
                CustomerInstruction.<CustomerInstruction>findById(assigned.caseId()).revision);
        status(409, () -> service.closeWithoutEligiblePerson(company, assigned.caseId(), revision, "Zu spät",
                "company-demo"));
        QuarkusTransaction.requiringNew().run(() -> assertEquals(Status.NACHWEIS_VORHANDEN,
                CustomerInstruction.<CustomerInstruction>findById(assigned.caseId()).status));
    }

    @Test
    void correctionPreservesConfirmationAndBlocksNewRelease() throws Exception {
        var open = service.startPilot(company, order()).orElseThrow();
        long id = open.caseId();
        var assigned = service.replace(company, id, open.revision(), replacement, "tester");
        var original = service.confirmPilot(company, id, assigned.revision(), replacement, "Person", "Beleg");
        long revision = service.startPilot(company, order()).orElseThrow().revision();
        assertNull(service.result(company, id).orElseThrow().correction());
        status(404, () -> service.result(foreignCompany, id));
        status(404, () -> service.correctPilot(foreignCompany, id, revision, "Falscher Beleg", "tester"));
        status(400, () -> service.correctPilot(company, id, revision, " ", "tester"));
        status(400, () -> service.correctPilot(company, id, revision, "a\0b", "tester"));
        status(409, () -> service.correctPilot(company, id, assigned.revision(), "Falscher Beleg", "tester"));

        var barrier = new CyclicBarrier(2);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var a = executor.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                return correctionStatus(id, revision, "Falscher Beleg");
            });
            var b = executor.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                return correctionStatus(id, revision, "Falsche Person");
            });
            assertEquals(List.of(200, 409), IntStream.of(a.get(20, TimeUnit.SECONDS),
                    b.get(20, TimeUnit.SECONDS)).sorted().boxed().toList());
        } finally {
            executor.shutdownNow();
        }
        var result = service.result(company, id).orElseThrow();
        assertEquals(original, result.original());
        var correction = result.correction();
        assertEquals(company, correction.companyId());
        assertEquals(original.serviceKey(), correction.serviceKey());
        assertEquals("tester", correction.actor());
        assertTrue(correction.correctedAt() != null);
        assertTrue(List.of("Falscher Beleg", "Falsche Person").contains(correction.reason()));
        assertEquals(correction, service.correctPilot(company, id, revision, correction.reason(), "tester"));
        status(409, () -> service.correctPilot(company, id, revision, correction.reason(), "other"));
        status(404, () -> service.confirmPilot(company, id, assigned.revision(), other, "Person", "Beleg"));
        status(409, () -> service.confirmPilot(company, id, assigned.revision(), replacement, "Person", "Beleg"));
        long current = service.startPilot(company, order()).orElseThrow().revision();
        status(409, () -> service.replace(company, id, current, other, "tester"));
        assertEquals(result, service.result(company, id).orElseThrow());
    }

    private int correctionStatus(long id, long revision, String reason) {
        try {
            service.correctPilot(company, id, revision, reason, "tester");
            return 200;
        } catch (ApiException exception) {
            return exception.getStatus();
        }
    }

    @Test
    void unknownAndUnsupportedSnapshotsNeverCreateCases() {
        assertTrue(service.startPilot(company, snapshot(1, false, false, false)).isEmpty());
        assertTrue(service.startPilot(company, snapshot(1, false, true, true)).isEmpty());
        status(400, () -> service.startPilot(company, snapshot(2, false, true, false)));
        status(400, () -> service.startPilot(company, snapshot(1, true, true, false)));
        status(400, () -> service.startPilot(company, snapshot(1, false, null, false)));
        assertEquals(0, QuarkusTransaction.requiringNew().call(() ->
                CustomerInstruction.count("seller.id", seller)));
    }

    @Test
    void concurrentDuplicateOrderEventsAndConflictingSnapshot() throws Exception {
        var barrier = new CyclicBarrier(2);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var a = executor.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                return service.startPilot(company, order()).orElseThrow();
            });
            var b = executor.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                return service.startPilot(company, order()).orElseThrow();
            });
            assertEquals(a.get(20, TimeUnit.SECONDS), b.get(20, TimeUnit.SECONDS));
            assertEquals(1, QuarkusTransaction.requiringNew().call(() ->
                    CustomerInstruction.count("seller.id", seller)));
            status(409, () -> service.startPilot(company,
                    new PilotOrder(seller, seller, other, area, 1, false, true, false)));
            status(409, () -> service.startPilot(company, snapshot(1, false, true, true)));
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void storedPreviewUsesOnlySnapshotAndDoesNotCreateCases() {
        prepareStoredOrder();
        assertEquals(CustomerInstructionService.Relevance.RELEVANT,
                service.previewStored(company, storedOrder, storedPosition, true));
        assertEquals(CustomerInstructionService.Relevance.UNRESOLVED,
                service.previewStored(company, storedOrder, storedPosition, false));
        assertTrue(service.startStored(company, storedOrder, storedPosition, false).isEmpty());

        QuarkusTransaction.requiringNew().run(() -> {
            Product article = Product.findById(product);
            article.requiresInstruction = false;
            article.specialistArea = null;
        });
        assertEquals(CustomerInstructionService.Relevance.RELEVANT,
                service.previewStored(company, storedOrder, storedPosition, true));
        assertEquals(0, QuarkusTransaction.requiringNew().call(() -> CustomerInstruction.count("seller.id", replacement)));
    }

    @Test
    void storedEligibilityTenantAndPilotCollisionAreIsolated() {
        prepareStoredOrder();
        var assignment = service.startStored(company, storedOrder, storedPosition, true).orElseThrow();
        assertEquals("stored-test:" + storedOrder + ":" + storedPosition, assignment.serviceKey());
        assertEquals(Status.ZUGETEILT, assignment.status());
        assertEquals(replacement, assignment.assignedPartnerId());
        assertEquals(assignment, service.startStored(company, storedOrder, storedPosition, true).orElseThrow());
        status(404, () -> service.previewStored(foreignCompany, storedOrder, storedPosition, false));
        status(404, () -> service.startStored(foreignCompany, storedOrder, storedPosition, false));
        status(404, () -> service.previewStored(company, storedOrder, storedPosition + 9999, false));
        long differentOrder = store(OrderPurpose.CUSTOMER, null, true, area, 1);
        status(404, () -> service.startStored(company, differentOrder, storedPosition, true));
        var pilotSameReferences = service.startPilot(company, new PilotOrder(storedOrder, storedPosition,
                seller, area, 1, false, true, false)).orElseThrow();
        assertEquals(storedOrder + ":" + storedPosition, pilotSameReferences.serviceKey());
        var result = service.confirmPilot(company, assignment.caseId(), assignment.revision(), replacement,
                "Testperson", "Testbeleg");
        assertEquals(storedOrder, result.orderReference());
        assertEquals(storedPosition, result.positionReference());
        assertEquals(assignment.serviceKey(), result.serviceKey());
        assertTrue(pilotSameReferences.caseId() != assignment.caseId());
        assertEquals(1, countAssignments(assignment.caseId()));
    }

    @Test
    void sellerDeactivatedAfterSnapshotReadIsNotAssigned() {
        prepareStoredOrder();
        QuarkusTransaction.requiringNew().run(() -> {
            OrderItem line = OrderItem.findById(storedPosition);
            assertTrue(line.order.partner.active);
            QuarkusTransaction.requiringNew().run(() ->
                    Partner.<Partner>findById(replacement).active = false);

            var result = service.startStored(company, storedOrder, storedPosition, true).orElseThrow();
            assertEquals(Status.ZUTEILUNG_ERFORDERLICH, result.status());
            assertNull(result.assignedPartnerId());
        });
    }

    @Test
    void simultaneousStoredRetriesCreateOneCase() throws Exception {
        prepareStoredOrder();
        var barrier = new CyclicBarrier(2);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var a = executor.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                return service.startStored(company, storedOrder, storedPosition, true).orElseThrow();
            });
            var b = executor.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                return service.startStored(company, storedOrder, storedPosition, true).orElseThrow();
            });
            assertEquals(a.get(20, TimeUnit.SECONDS), b.get(20, TimeUnit.SECONDS));
            assertEquals(1, QuarkusTransaction.requiringNew().call(() -> CustomerInstruction.count(
                    "company.id = ?1 and orderReference = ?2 and positionReference = ?3",
                    company, -storedOrder, storedPosition)));
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void storedRelevanceDistinguishesExcludedAndUnresolvedFacts() {
        long ownNull = store(OrderPurpose.OWN, null, true, area, 1);
        long ownDiscounted = store(OrderPurpose.OWN, BigDecimal.TEN, true, area, 1);
        long ownZero = store(OrderPurpose.OWN, BigDecimal.ZERO, true, area, 1);
        long explicitlyNotRequired = store(OrderPurpose.CUSTOMER, null, false, area, 1);
        long customerDiscount = store(OrderPurpose.CUSTOMER, BigDecimal.TEN, true, area, 1);
        long noArea = store(OrderPurpose.CUSTOMER, null, true, null, 1);
        long noRequirement = store(OrderPurpose.CUSTOMER, null, null, area, 1);
        long twoUnits = store(OrderPurpose.CUSTOMER, null, true, area, 2);
        assertEquals(CustomerInstructionService.Relevance.UNRESOLVED,
                service.previewStored(company, ownNull, positionFor(ownNull), true));
        assertEquals(CustomerInstructionService.Relevance.UNRESOLVED,
                service.previewStored(company, ownZero, positionFor(ownZero), true));
        assertEquals(CustomerInstructionService.Relevance.EXCLUDED,
                service.previewStored(company, ownDiscounted, positionFor(ownDiscounted), true));
        assertEquals(CustomerInstructionService.Relevance.EXCLUDED,
                service.previewStored(company, explicitlyNotRequired, positionFor(explicitlyNotRequired), true));
        assertEquals(CustomerInstructionService.Relevance.UNRESOLVED,
                service.previewStored(company, customerDiscount, positionFor(customerDiscount), true));
        assertEquals(CustomerInstructionService.Relevance.UNRESOLVED,
                service.previewStored(company, noArea, positionFor(noArea), true));
        assertEquals(CustomerInstructionService.Relevance.UNRESOLVED,
                service.previewStored(company, noRequirement, positionFor(noRequirement), true));
        assertEquals(CustomerInstructionService.Relevance.UNRESOLVED,
                service.previewStored(company, twoUnits, positionFor(twoUnits), true));
        assertTrue(service.startStored(company, ownNull, positionFor(ownNull), true).isEmpty());
        assertTrue(service.startStored(company, ownZero, positionFor(ownZero), true).isEmpty());
        assertTrue(service.startStored(company, ownDiscounted, positionFor(ownDiscounted), true).isEmpty());
    }

    @Test
    void concurrentReplacementFromSameRevisionCannotBothWin() throws Exception {
        var open = service.startPilot(company, order()).orElseThrow();
        var barrier = new CyclicBarrier(2);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var a = executor.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                return replaceStatus(open, replacement);
            });
            var b = executor.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                return replaceStatus(open, other);
            });
            assertEquals(List.of(200, 409), IntStream.of(a.get(20, TimeUnit.SECONDS),
                    b.get(20, TimeUnit.SECONDS)).sorted().boxed().toList());
            assertEquals(1, countAssignments(open.caseId()));
        } finally {
            executor.shutdownNow();
        }
    }

    private int replaceStatus(CustomerInstructionService.Assignment open, long partnerId) {
        try {
            service.replace(company, open.caseId(), open.revision(), partnerId, "parallel-test");
            return 200;
        } catch (ApiException exception) {
            return exception.getStatus();
        }
    }

    private void prepareStoredOrder() {
        storedOrder = store(OrderPurpose.CUSTOMER, null, true, area, 1);
        storedPosition = positionFor(storedOrder);
    }

    private long store(OrderPurpose purpose, BigDecimal discount, Boolean required, Long areaId, int quantity) {
        return QuarkusTransaction.requiringNew().call(() -> createStoredOrder(
                Partner.findById(replacement), Product.findById(product),
                purpose, discount, required, areaId == null ? null : SpecialistArea.findById(areaId), quantity));
    }

    private long positionFor(long orderId) {
        return QuarkusTransaction.requiringNew().call(() -> OrderItem.<OrderItem>find("order.id", orderId)
                .firstResult().id);
    }

    private long createStoredOrder(Partner buyer, Product article, OrderPurpose purpose,
            BigDecimal discount, Boolean required, SpecialistArea specialistArea, int quantity) {
        Kunde customer = new Kunde();
        customer.ownerPartner = buyer;
        customer.lastName = "Testkunde";
        customer.customerType = CustomerType.PRIVAT;
        customer.address = new Address("Teststraße 1", "4020", "Linz", "Österreich");
        customer.persist();
        storedCustomers.add(customer.id);
        Order stored = new Order();
        stored.partner = buyer;
        stored.kunde = customer;
        stored.orderValue = BigDecimal.TEN;
        stored.purpose = purpose;
        stored.persist();
        storedOrders.add(stored.id);
        OrderItem line = new OrderItem();
        line.order = stored;
        line.product = article;
        line.quantity = quantity;
        line.unitPriceSnapshot = BigDecimal.TEN;
        line.specialistArea = specialistArea;
        line.requiresInstructionSnapshot = required;
        line.ownDiscountPercent = discount;
        line.persist();
        return stored.id;
    }

    private PilotOrder order() {
        return snapshot(1, false, true, false);
    }

    private PilotOrder snapshot(int quantity, boolean set, Boolean required, Boolean excluded) {
        return new PilotOrder(seller, seller, seller, area, quantity, set, required, excluded);
    }

    private static void status(int expected, Runnable action) {
        assertEquals(expected, assertThrows(ApiException.class, action::run).getStatus());
    }

    private static long countAssignments(long id) {
        return QuarkusTransaction.requiringNew().call(() -> InstructionAssignment.count("instruction.id", id));
    }

    private static Partner partner(CompanyProfile company, String name) {
        Partner partner = new Partner();
        partner.company = company;
        partner.partnerNumber = "I-" + System.nanoTime();
        partner.firstName = name;
        partner.lastName = "Test";
        partner.address = new Address("Teststraße 3", "4020", "Linz", "Österreich");
        partner.taxIdentifier = new BusinessTaxIdentifier("AT", BusinessTaxIdentifierType.VAT_ID, "ATU00000000");
        partner.commissionPercent = BigDecimal.ZERO;
        partner.persist();
        return partner;
    }

    private static void qualify(Partner partner, SpecialistArea area, Product product) {
        PartnerTraining training = new PartnerTraining();
        training.company = partner.company;
        training.partner = partner;
        training.specialistArea = area;
        training.kind = PartnerTraining.Kind.GRUNDSCHULUNG;
        training.trainedOn = LocalDate.now(PartnerTrainingService.ZONE).minusDays(400);
        training.createdBy = "tester";
        training.persist();
        PartnerOwnership ownership = new PartnerOwnership();
        ownership.company = partner.company;
        ownership.partner = partner;
        ownership.product = product;
        ownership.specialistArea = area;
        ownership.since = LocalDate.now(PartnerTrainingService.ZONE);
        ownership.proofReference = "Testbeleg";
        ownership.createdBy = "tester";
        ownership.persist();
    }
}
