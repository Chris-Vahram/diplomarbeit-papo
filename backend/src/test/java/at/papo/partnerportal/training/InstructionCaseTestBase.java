package at.papo.partnerportal.training;

import at.papo.partnerportal.business.BusinessTaxIdentifier;
import at.papo.partnerportal.business.BusinessTaxIdentifierType;
import at.papo.partnerportal.business.CompanyProfile;
import at.papo.partnerportal.category.SpecialistArea;
import at.papo.partnerportal.common.Address;
import at.papo.partnerportal.customer.Kunde;
import at.papo.partnerportal.mail.InstructionEmail;
import at.papo.partnerportal.order.Order;
import at.papo.partnerportal.order.OrderItem;
import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.product.Product;
import at.papo.partnerportal.product.ProductGroup;
import at.papo.partnerportal.support.KeycloakTestTokens;
import at.papo.partnerportal.support.TestCompanies;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.restassured.response.ValidatableResponse;
import jakarta.inject.Inject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static io.restassured.RestAssured.given;

// Shared company one fixture for the instruction REST tests: area, qualifying article, a seller and two
// possible replacements, plus one real order case per orderCase() call.
abstract class InstructionCaseTestBase {

    protected static final String PATH = "/api/company/instructions";
    protected static final String PILOT_ARTICLES = "papo.instruction.pilot.articles";

    @Inject CustomerInstructionService service;
    @Inject KeycloakTestTokens tokens;

    private String previousConfig;
    protected String token;
    protected long companyId;
    protected long areaId;
    protected long productId;
    protected long sellerId;
    protected long firstId;
    protected long secondId;
    protected final List<Long> orderIds = new ArrayList<>();
    protected final List<Long> customerIds = new ArrayList<>();

    @BeforeEach
    void setUp() {
        previousConfig = System.getProperty(PILOT_ARTICLES);
        token = tokens.tokenFor("company-demo", "company-demo");
        QuarkusTransaction.requiringNew().run(() -> {
            CompanyProfile company = TestCompanies.one();
            companyId = company.id;
            SpecialistArea area = new SpecialistArea();
            area.company = company;
            area.code = "CI" + System.nanoTime() % 100_000_000;
            area.name = "Firmenfall " + area.code;
            area.normalizedName = area.name.toLowerCase(Locale.ROOT);
            area.persist();
            areaId = area.id;
            Product product = new Product();
            product.company = company;
            product.name = "Testgerät";
            product.setArticleNumber(area.code);
            product.setNetPriceAt(BigDecimal.TEN, BigDecimal.valueOf(20));
            product.productGroup = ProductGroup.A;
            product.specialistArea = area;
            product.requiresInstruction = true;
            product.qualifiesOwnership = true;
            product.persist();
            productId = product.id;
            sellerId = partner(company, "Verkauf");
            firstId = partner(company, "Ersatz Eins");
            secondId = partner(company, "Ersatz Zwei");
        });
        System.setProperty(PILOT_ARTICLES, companyId + ":" + productId);
    }

    @AfterEach
    void tearDown() {
        if (previousConfig == null) System.clearProperty(PILOT_ARTICLES);
        else System.setProperty(PILOT_ARTICLES, previousConfig);
        QuarkusTransaction.requiringNew().run(() -> {
            InstructionEmail.delete("instruction.specialistArea.id", areaId);
            InstructionProof.delete("instruction.specialistArea.id", areaId);
            InstructionAssignment.delete("instruction.specialistArea.id", areaId);
            CustomerInstruction.delete("specialistArea.id", areaId);
            orderIds.forEach(id -> Order.deleteById(id));
            customerIds.forEach(id -> Kunde.deleteById(id));
            PartnerOwnership.delete("product.id", productId);
            PartnerTraining.delete("specialistArea.id", areaId);
            Product.deleteById(productId);
            SpecialistArea.deleteById(areaId);
            List.of(sellerId, firstId, secondId).forEach(id -> Partner.deleteById(id));
        });
    }

    protected ValidatableResponse detail(long id) {
        return given().auth().oauth2(token).get(PATH + "/" + id).then().statusCode(200);
    }

    protected long revision(long id) {
        return detail(id).extract().jsonPath().getLong("revision");
    }

    protected ValidatableResponse assign(long id, Long revision, Long partnerId, String reason) {
        Map<String, Object> body = new HashMap<>();
        body.put("revision", revision);
        body.put("partnerId", partnerId);
        body.put("reason", reason);
        return given().auth().oauth2(token).contentType("application/json").body(body)
                .put(PATH + "/" + id + "/assignment").then();
    }

    protected long orderCase() {
        return QuarkusTransaction.requiringNew().call(() -> {
            Kunde customer = new Kunde();
            customer.ownerPartner = Partner.findById(sellerId);
            customer.firstName = "Kundin";
            customer.lastName = "Einschulung";
            customer.address = new Address("Kundengasse 7", "4020", "Linz", "AT");
            customer.persist();
            customerIds.add(customer.id);
            Order order = new Order();
            order.partner = customer.ownerPartner;
            order.kunde = customer;
            order.snapshotCustomer(customer);
            order.orderValue = BigDecimal.TEN;
            OrderItem item = new OrderItem();
            item.order = order;
            item.product = Product.findById(productId);
            item.quantity = 1;
            item.unitPriceSnapshot = BigDecimal.TEN;
            item.specialistArea = SpecialistArea.findById(areaId);
            item.requiresInstructionSnapshot = true;
            order.items.add(item);
            order.persist();
            orderIds.add(order.id);
            service.startOrderPilot(order);
            return CustomerInstruction.<CustomerInstruction>find("orderReference = ?1 and positionReference = ?2",
                    order.id, -item.id).firstResult().id;
        });
    }

    protected static long partner(CompanyProfile company, String lastName) {
        Partner partner = new Partner();
        partner.company = company;
        partner.partnerNumber = "CI-" + System.nanoTime();
        partner.firstName = "Test";
        partner.lastName = lastName;
        partner.address = new Address("Teststraße 1", "4020", "Linz", "Österreich");
        partner.taxIdentifier = new BusinessTaxIdentifier("AT", BusinessTaxIdentifierType.VAT_ID, "ATU00000000");
        partner.commissionPercent = BigDecimal.ZERO;
        partner.persist();
        return partner.id;
    }

    protected void qualify(long partnerId) {
        QuarkusTransaction.requiringNew().run(() -> {
            Partner partner = Partner.findById(partnerId);
            PartnerTraining training = new PartnerTraining();
            training.company = partner.company;
            training.partner = partner;
            training.specialistArea = SpecialistArea.findById(areaId);
            training.kind = PartnerTraining.Kind.GRUNDSCHULUNG;
            training.trainedOn = LocalDate.now(PartnerTrainingService.ZONE);
            training.createdBy = "test";
            training.persist();
            PartnerOwnership ownership = new PartnerOwnership();
            ownership.company = partner.company;
            ownership.partner = partner;
            ownership.specialistArea = training.specialistArea;
            ownership.product = Product.findById(productId);
            ownership.since = training.trainedOn;
            ownership.proofReference = "Test";
            ownership.createdBy = "test";
            ownership.persist();
        });
    }

    protected ValidatableResponse reason(long id, String action, Long revision, String reason) {
        Map<String, Object> body = new HashMap<>();
        body.put("revision", revision);
        body.put("reason", reason);
        return given().auth().oauth2(token).contentType("application/json").body(body)
                .post(PATH + "/" + id + "/" + action).then();
    }
}
