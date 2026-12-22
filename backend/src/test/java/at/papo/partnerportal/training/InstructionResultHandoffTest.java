package at.papo.partnerportal.training;

import at.papo.partnerportal.category.SpecialistArea;
import at.papo.partnerportal.order.OrderItem;
import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.support.TestCompanies;
import at.papo.partnerportal.training.CustomerInstructionService.Outcome;
import at.papo.partnerportal.training.CustomerInstructionService.PilotResult;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.runtime.LaunchMode;
import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Contract between instructions and the commission ledger (task 2.5). The consumer below stands in for
// Tobias' later bonus booking: it only stores which result it processed, no amounts.
@QuarkusTest
class InstructionResultHandoffTest extends PartnerCaseTestBase {

    private static final String KEY = "company_id, service_key, kind";

    @BeforeEach
    void createConsumerTable() {
        sql("create table test_instruction_booking (company_id bigint not null, service_key varchar(100) not null, "
                + "kind varchar(20) not null, partner_id bigint, primary key (" + KEY + "))");
        // Stands for the money: no unique key, so a second booking would show.
        sql("create table test_instruction_effect (company_id bigint not null, service_key varchar(100) not null, "
                + "kind varchar(20) not null)");
    }

    @AfterEach
    void dropConsumerTable() {
        sql("drop table test_instruction_booking");
        sql("drop table test_instruction_effect");
    }

    @Test
    void resultCarriesPartnerAndDayOfTheInstruction() {
        long open = assignedCase();
        long id = confirmed();
        LocalDate yesterday = LocalDate.now(PartnerTrainingService.ZONE).minusDays(1);
        sql("update instruction_proof set performedon = '" + yesterday + "' where instruction_id = " + id);

        List<PilotResult> results = service.results(companyId);
        assertTrue(results.stream().noneMatch(r -> r.original().serviceKey().equals(key(open))));
        PilotResult result = find(id);
        assertEquals(demoId, result.original().performingPartnerId());
        assertEquals(Outcome.DURCHGEFUEHRT, result.original().outcome());
        assertEquals(yesterday, result.performedOn());
        assertEquals(LocalDate.now(PartnerTrainingService.ZONE),
                LocalDate.ofInstant(result.original().completedAt(), PartnerTrainingService.ZONE));
        assertNull(result.correction());
        assertEquals(result, service.result(companyId, id).orElseThrow());
    }

    @Test
    void repeatedAndConcurrentFetchesProcessOnce() throws Exception {
        long id = confirmed();
        CyclicBarrier barrier = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var runs = List.of(1, 2).stream().map(run -> pool.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                consume(companyId);
                return null;
            })).toList();
            for (var run : runs) run.get(30, TimeUnit.SECONDS);
        }
        consume(companyId);
        assertEquals(List.of("RESULT"), kinds(companyId, id));
    }

    @Test
    void crashBeforeTheCommitIsRepeated() {
        long id = confirmed();
        assertThrows(IllegalStateException.class, () -> QuarkusTransaction.requiringNew().run(() -> {
            process(companyId);
            throw new IllegalStateException("crash probe");
        }));
        assertEquals(List.of(), kinds(companyId, id));
        consume(companyId);
        assertEquals(List.of("RESULT"), kinds(companyId, id));
    }

    @Test
    void correctionBeforeProcessingReleasesNothingAndAfterwardsCountersOnce() {
        long early = confirmed();
        correct(early);
        long late = confirmed();
        consume(companyId);
        assertEquals(List.of(), kinds(companyId, early));
        assertEquals(List.of("RESULT"), kinds(companyId, late));

        // The correction of an old case must still be found although newer cases were processed.
        correct(late);
        long newer = confirmed();
        consume(companyId);
        consume(companyId);
        assertEquals(List.of("CORRECTION", "RESULT"), kinds(companyId, late));
        assertEquals(List.of("RESULT"), kinds(companyId, newer));
        PilotResult corrected = find(late);
        assertEquals(corrected.original().serviceKey(), corrected.correction().serviceKey());
        assertNotNull(corrected.performedOn());
    }

    @Test
    void closureHasNoPartnerAndNoDay() {
        long id = orderCase();
        QuarkusTransaction.requiringNew().run(() -> PartnerTraining.delete("specialistArea.id", areaId));
        reason(id, "closure", revision(id), "Niemand berechtigt").statusCode(200);
        PilotResult result = find(id);
        assertEquals(Outcome.KEINE_BERECHTIGTE_PERSON, result.original().outcome());
        assertEquals("Niemand berechtigt", result.original().reason());
        assertNull(result.original().performingPartnerId());
        assertNull(result.performedOn());
        consume(companyId);
        assertEquals(1, count("service_key = '" + key(id) + "' and kind = 'RESULT' and partner_id is null"));
        correct(id);
        consume(companyId);
        assertEquals(List.of("CORRECTION", "RESULT"), kinds(companyId, id));
    }

    @Test
    void companiesWithTheSameServiceKeyAndOtherSourcesStaySeparate() {
        long id = confirmed();
        String key = key(id);
        long[] foreign = QuarkusTransaction.requiringNew().call(() -> {
            CustomerInstruction own = CustomerInstruction.findById(id);
            SpecialistArea area = new SpecialistArea();
            area.company = TestCompanies.two();
            area.code = "H" + System.nanoTime() % 100_000_000;
            area.name = "Fremd " + area.code;
            area.normalizedName = area.name.toLowerCase(java.util.Locale.ROOT);
            area.persist();
            CustomerInstruction other = new CustomerInstruction();
            other.company = area.company;
            other.orderReference = own.orderReference;
            other.positionReference = own.positionReference;
            other.seller = Partner.find("company", area.company).firstResult();
            other.assignedPartner = other.seller;
            other.specialistArea = area;
            other.status = CustomerInstruction.Status.NACHWEIS_VORHANDEN;
            other.confirmedAt = Instant.now();
            other.confirmedBy = "Fremd";
            other.proofReference = "x";
            other.persist();
            return new long[] {area.company.id, other.id, area.id};
        });
        try {
            for (long company : new long[] {companyId, foreign[0]}) {
                assertTrue(service.results(company).stream().allMatch(r -> r.original().companyId().equals(company)));
            }
            assertEquals(List.of(key), service.results(foreign[0]).stream().map(r -> r.original().serviceKey()).toList());
            consume(companyId);
            consume(foreign[0]);
            assertEquals(2, count("service_key = '" + key + "'"));
            assertEquals(1, count("company_id = " + companyId + " and partner_id = " + demoId + " and service_key = '" + key + "'"));
        } finally {
            QuarkusTransaction.requiringNew().run(() -> {
                CustomerInstruction.deleteById(foreign[1]);
                SpecialistArea.deleteById(foreign[2]);
            });
        }

        // A synthetic confirmation of the same order line is no result for the ledger.
        long orderId = orderIds.getFirst();
        long positionId = QuarkusTransaction.requiringNew().call(() ->
                OrderItem.<OrderItem>find("order.id", orderId).firstResult().id);
        var synthetic = service.startPilot(companyId, new CustomerInstructionService.PilotOrder(
                orderId, positionId, demoId, areaId, 1, false, true, false)).orElseThrow();
        service.confirmPilot(companyId, synthetic.caseId(), synthetic.revision(), demoId, "Testperson", "Testbeleg");
        assertTrue(service.results(companyId).stream().noneMatch(r -> r.original().serviceKey().equals(synthetic.serviceKey())));
    }

    @Test
    void normalModeReturnsNothing() {
        confirmed();
        assertFalse(service.results(companyId).isEmpty());
        LaunchMode.set(LaunchMode.NORMAL);
        try {
            assertTrue(service.results(companyId).isEmpty());
        } finally {
            LaunchMode.set(LaunchMode.TEST);
        }
    }

    // --- stand-in for the commission ledger ---

    private void consume(long company) {
        QuarkusTransaction.requiringNew().run(() -> process(company));
    }

    // Unique key and booking in one transaction; only the first insert of a key books.
    private void process(long company) {
        for (PilotResult result : service.results(company)) {
            String key = result.original().serviceKey();
            if (result.correction() == null) {
                insert(company, key, "RESULT", result.original().performingPartnerId());
            } else if (count("company_id = " + company + " and service_key = '" + key + "' and kind = 'RESULT'") > 0) {
                insert(company, key, "CORRECTION", result.original().performingPartnerId());
            }
        }
    }

    private static void insert(long company, String key, String kind, Long partner) {
        int first = Partner.getEntityManager().createNativeQuery("insert into test_instruction_booking values (?1, ?2, ?3, "
                        + "cast(?4 as bigint)) on conflict (" + KEY + ") do nothing")
                .setParameter(1, company).setParameter(2, key).setParameter(3, kind)
                .setParameter(4, partner == null ? null : partner.toString()).executeUpdate();
        if (first == 1) {
            Partner.getEntityManager().createNativeQuery("insert into test_instruction_effect values (?1, ?2, ?3)")
                    .setParameter(1, company).setParameter(2, key).setParameter(3, kind).executeUpdate();
        }
    }

    private static long count(String where) {
        return QuarkusTransaction.joiningExisting().call(() -> ((Number) Partner.getEntityManager()
                .createNativeQuery("select count(*) from test_instruction_booking where " + where).getSingleResult()).longValue());
    }

    private List<String> kinds(long company, long id) {
        String key = key(id);
        return QuarkusTransaction.requiringNew().call(() -> Partner.getEntityManager().createNativeQuery(
                        "select kind from test_instruction_effect where company_id = ?1 and service_key = ?2 order by kind",
                        String.class).setParameter(1, company).setParameter(2, key).getResultList());
    }

    private static void sql(String statement) {
        QuarkusTransaction.requiringNew().run(() ->
                Partner.getEntityManager().createNativeQuery(statement).executeUpdate());
    }

    private long confirmed() {
        long id = assignedCase();
        confirm(id, online(acceptedRevision(id)), null).statusCode(200);
        return id;
    }

    private void correct(long id) {
        reason(id, "correction", revision(id), "Falscher Kunde").statusCode(200);
    }

    private PilotResult find(long id) {
        String key = key(id);
        return service.results(companyId).stream().filter(r -> r.original().serviceKey().equals(key)).findFirst().orElseThrow();
    }

    private static String key(long id) {
        return QuarkusTransaction.requiringNew().call(() -> {
            CustomerInstruction instruction = CustomerInstruction.findById(id);
            return "order-test:" + instruction.orderReference + ":" + -instruction.positionReference;
        });
    }
}
