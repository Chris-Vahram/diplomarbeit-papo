package at.papo.partnerportal.seed;

import at.papo.partnerportal.category.Category;
import at.papo.partnerportal.category.CategoryNames;
import at.papo.partnerportal.career.CareerLevel;
import at.papo.partnerportal.career.CareerLevelRate;
import at.papo.partnerportal.commission.CommissionModel;
import at.papo.partnerportal.commission.CommissionService;
import at.papo.partnerportal.business.BusinessTaxIdentifier;
import at.papo.partnerportal.business.BusinessTaxIdentifierMigrationService;
import at.papo.partnerportal.business.BusinessTaxIdentifierType;
import at.papo.partnerportal.business.CompanyLogin;
import at.papo.partnerportal.business.CompanyProfile;
import at.papo.partnerportal.business.CompanyTenancyMigrationService;
import at.papo.partnerportal.business.TradeRegisterIdentifier;
import at.papo.partnerportal.business.TradeRegisterIdentifierType;
import at.papo.partnerportal.common.Address;
import at.papo.partnerportal.customer.DoiStatus;
import at.papo.partnerportal.customer.CustomerLanguage;
import at.papo.partnerportal.customer.CustomerMasterDataMigrationService;
import at.papo.partnerportal.customer.CustomerType;
import at.papo.partnerportal.customer.Kunde;
import at.papo.partnerportal.doi.CustomerDoiMigrationService;
import at.papo.partnerportal.enablement.ProductEnablement;
import at.papo.partnerportal.legal.LegalTextArchive;
import at.papo.partnerportal.order.Order;
import at.papo.partnerportal.order.OrderItem;
import at.papo.partnerportal.order.OrderStatus;
import at.papo.partnerportal.order.OrderCustomerSnapshotMigrationService;
import at.papo.partnerportal.order.OriginMigrationService;
import at.papo.partnerportal.order.PriceZone;
import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.partner.PartnerMasterDataMigrationService;
import at.papo.partnerportal.partner.Salutation;
import at.papo.partnerportal.partner.PartnerLogin;
import at.papo.partnerportal.category.SpecialistArea;
import at.papo.partnerportal.product.ArticleMasterMigrationService;
import at.papo.partnerportal.product.ArticleTax;
import at.papo.partnerportal.product.ProductGroup;
import at.papo.partnerportal.product.ArticleTaxMigrationService;
import at.papo.partnerportal.product.DemoPngGenerator;
import at.papo.partnerportal.product.Product;
import at.papo.partnerportal.product.ProductImage;
import at.papo.partnerportal.product.ProductImageDto;
import at.papo.partnerportal.product.ProductImageService;
import at.papo.partnerportal.shop.PartnerShop;
import at.papo.partnerportal.shop.ShopKennung;
import at.papo.partnerportal.shop.ShopPage;
import at.papo.partnerportal.shop.ShopPermissions;
import at.papo.partnerportal.shop.ShopSettingsService;
import at.papo.partnerportal.shop.ShopPageService;
import at.papo.partnerportal.shop.ShopPublicationService;
import at.papo.partnerportal.shop.ShopEditorRequests;
import at.papo.partnerportal.shop.ShopEditorService;
import at.papo.partnerportal.shop.ShopReviewDtos;
import at.papo.partnerportal.shop.ShopReviewService;
import at.papo.partnerportal.shop.ShopSnapshot;
import at.papo.partnerportal.shop.ShopThemeDto;
import com.fasterxml.jackson.databind.node.ObjectNode;
import at.papo.partnerportal.training.PartnerTraining;
import at.papo.partnerportal.training.PartnerOwnership;
import io.quarkus.runtime.LaunchMode;
import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

// Dev/test always seed (LaunchMode DEVELOPMENT/TEST), matching the drop-and-create
// schema strategy for those profiles (docs/CONVENTIONS.md, docs/SETUP.md). Under
// LaunchMode.NORMAL (packaged/deployed runs, e.g. the VM) seeding only happens when
// explicitly opted into via papo.seed-demo-data=true (SEED_DEMO_DATA env var, VM-local
// .env.prod only - see docs/DEPLOYMENT.md); it must be turned off again before real
// customer partners/articles are onboarded. Not a raw import.sql: Hibernate's default
// pooled sequence optimizer (block size 50) would collide hand-picked seed ids with the
// first id the app allocates at runtime, so seed rows are persisted through Panache
// like any other entity and let Hibernate assign ids itself.
@ApplicationScoped
public class DemoDataSeeder {

    @Inject
    CommissionService commissionService;

    @Inject
    ProductImageService productImageService;


    @Inject
    BusinessTaxIdentifierMigrationService businessTaxIdentifierMigrationService;

    @Inject
    CompanyTenancyMigrationService companyTenancyMigrationService;

    @Inject
    ArticleTaxMigrationService articleTaxMigrationService;

    @Inject
    ArticleMasterMigrationService articleMasterMigrationService;

    @Inject
    PartnerMasterDataMigrationService partnerMasterDataMigrationService;

    @Inject
    CustomerMasterDataMigrationService customerMasterDataMigrationService;

    @Inject
    OriginMigrationService originMigrationService;

    @Inject
    CustomerDoiMigrationService customerDoiMigrationService;

    @Inject
    OrderCustomerSnapshotMigrationService orderCustomerSnapshotMigrationService;

    @Inject
    LegalTextArchive legalTextArchive;

    @Inject
    at.papo.partnerportal.training.InstructionStatusMigrationService instructionStatusMigrationService;

    @Inject
    at.papo.partnerportal.career.CareerLevelMigrationService careerLevelMigrationService;

    @Inject
    at.papo.partnerportal.customer.OwnCustomerMigrationService ownCustomerMigrationService;

    @Inject
    at.papo.partnerportal.customer.OwnCustomerService ownCustomerService;

    @Inject
    ShopPageService shopPageService;

    @Inject
    ShopPublicationService shopPublicationService;

    @Inject
    at.papo.partnerportal.shop.ShopEnablementMigrationService shopEnablementMigrationService;

    @Inject
    at.papo.partnerportal.shop.ShopReviewMigrationService shopReviewMigrationService;

    @Inject
    ShopReviewService shopReviewService;

    @Inject
    ShopEditorService shopEditorService;

    @Inject
    ShopSettingsService shopSettingsService;

    // Company 1 of the current seed run (set by seedCompanyProfile).
    private CompanyProfile company;

    @ConfigProperty(name = "papo.seed-demo-data", defaultValue = "false")
    boolean seedDemoData;

    // Tests of pre-tenancy migrations switch the second dev/test company off.
    @ConfigProperty(name = "papo.seed.second-company", defaultValue = "true")
    boolean seedSecondCompany;

    @Transactional
    void onStart(@Observes StartupEvent event) {
        LaunchMode launchMode = LaunchMode.current();
        businessTaxIdentifierMigrationService.lockPartnerTable();
        if (shouldSeed(launchMode, Partner.count(), seedDemoData)) {
            seedCompanyProfile();
            seedPartners();
            // Fixed Keycloak user id of partner-demo exists only in the committed dev/test realms;
            // a deployed Keycloak generates its own id, so NORMAL mode never seeds a binding
            // (bind-partner-login-to-oidc-subject design "Dev/test identity").
            if (launchMode != LaunchMode.NORMAL) {
                seedPartnerDemoLogin(PARTNER_DEMO_SUBJECT, null);
                seedPartnerDemoLogin(PARTNER_DEMO_EVA_SUBJECT, "Eva Demo");
                seedCompanyLogin(COMPANY_DEMO_SUBJECT, company);
            }
            seedProducts();
            seedProductImages();
            seedEnablements();
            // A second, clearly fictitious company for cross-tenant checks; dev/test only
            // (add-company-tenancy D7: real companies are provisioned by the operator).
            if (launchMode != LaunchMode.NORMAL && seedSecondCompany) {
                seedCompanyTwo();
            }
            // Tests assume a clean order baseline, so seed orders only in dev or
            // in the explicit NORMAL+flag demo path.
            if (launchMode == LaunchMode.DEVELOPMENT || launchMode == LaunchMode.NORMAL) {
                seedOrders();
            }
            // Dev only: tests build their own shops, and the VM demo shop stays the partner's own.
            if (launchMode == LaunchMode.DEVELOPMENT) {
                seedDemoShop();
                seedShopReviews();
                seedShopPermissions();
                seedTrainings();
            }
        }
        businessTaxIdentifierMigrationService.migrate(launchMode != LaunchMode.NORMAL || seedDemoData);
        companyTenancyMigrationService.contract();
        articleTaxMigrationService.migrate();
        articleMasterMigrationService.migrate();
        partnerMasterDataMigrationService.migrate();
        originMigrationService.migrate();
        customerMasterDataMigrationService.migrate();
        orderCustomerSnapshotMigrationService.migrate();
        customerDoiMigrationService.migrate();
        legalTextArchive.migrate();
        instructionStatusMigrationService.migrate();
        careerLevelMigrationService.migrate();
        ownCustomerMigrationService.migrate();
        shopEnablementMigrationService.migrate();
        shopReviewMigrationService.migrate();
    }

    static boolean shouldSeed(LaunchMode launchMode, long partnerCount) {
        return shouldSeed(launchMode, partnerCount, false);
    }

    static boolean shouldSeed(LaunchMode launchMode, long partnerCount, boolean seedDemoData) {
        return partnerCount == 0 && (launchMode != LaunchMode.NORMAL || seedDemoData);
    }

    // Must match the "id" of partner-demo in keycloak/partnerportal-realm.json and the test realm.
    public static final String PARTNER_DEMO_SUBJECT = "7c1d9a2e-4b3f-4e5a-9d6c-2f8b1a0e5c01";
    // Fixed ids of partner-demo-eva, company-demo, company-zwei and partner-zwei in both committed realms.
    public static final String PARTNER_DEMO_EVA_SUBJECT = "c0a1d2e3-0000-4000-8000-000000000004";
    public static final String COMPANY_DEMO_SUBJECT = "c0a1d2e3-0000-4000-8000-000000000001";
    public static final String COMPANY_ZWEI_SUBJECT = "c0a1d2e3-0000-4000-8000-000000000002";
    public static final String PARTNER_ZWEI_SUBJECT = "c0a1d2e3-0000-4000-8000-000000000003";

    private void seedCompanyLogin(String subject, CompanyProfile owner) {
        CompanyLogin login = new CompanyLogin();
        login.oidcSubject = subject;
        login.company = owner;
        login.createdBy = "demo-seed";
        login.persist();
    }

    private void seedCompanyTwo() {
        CompanyProfile zwei = new CompanyProfile();
        zwei.businessName = "Testfirma Zwei GmbH";
        zwei.taxIdentifier = new BusinessTaxIdentifier("AT", BusinessTaxIdentifierType.VAT_ID, "ATU22222222");
        zwei.tradeRegisterIdentifier = new TradeRegisterIdentifier("AT", TradeRegisterIdentifierType.GISA, "87654321");
        zwei.persist();
        seedCompanyLogin(COMPANY_ZWEI_SUBJECT, zwei);

        CompanyProfile companyOne = company;
        company = zwei;
        persistPartner("Z-0001", "Zweitpartner Test OG", address("Teststraße", "2", "1010", "Wien"),
                "zweitpartner@example.at", "+43 1 2222222", "10.00", true, "ATU33333333");
        Partner partner = Partner.find("partnerNumber", "Z-0001").firstResult();
        PartnerLogin login = new PartnerLogin();
        login.oidcSubject = PARTNER_ZWEI_SUBJECT;
        login.partner = partner;
        login.createdBy = "demo-seed";
        login.persist();
        // Same category name as company 1 on purpose: category names are unique per company.
        persistProduct("Testartikel Zwei A", "10.00", "Artikel der Testfirma Zwei.", true, "Werkzeug", null);
        persistProduct("Testartikel Zwei B", "20.00", "Artikel der Testfirma Zwei.", true, null, null);
        productImageService.upload(zwei, DemoPngGenerator.solidColorPng(64, 64, 160, 60, 60), "Bild Zwei.png");
        for (String name : List.of("Testartikel Zwei A", "Testartikel Zwei B")) {
            ProductEnablement enablement = new ProductEnablement();
            enablement.partner = partner;
            enablement.product = product(name);
            enablement.persist();
        }
        company = companyOne;
    }

    // partner-demo is the shared login, partner-demo-eva a personal one of the same partner.
    private void seedPartnerDemoLogin(String subject, String personName) {
        PartnerLogin login = new PartnerLogin();
        login.oidcSubject = subject;
        login.personName = personName;
        login.partner = Partner.find("partnerNumber", "PARTNER-DEMO").firstResult();
        login.createdBy = "demo-seed";
        login.persist();
    }

    private void seedPartners() {
        // Canonical (upper-case) demo partner number; the login is linked via PartnerLogin (OIDC subject).
        persistPartner("PARTNER-DEMO", "Huemer GmbH", address("Hauptstraße", "12", "4020", "Linz"),
                "partner-demo@example.at", "+43 660 1234567", "10.00", true, "ATU12345678");
        // No linked Keycloak user yet — demonstrates the manual-provisioning gap (design.md).
        persistPartner("P-1002", "Sanitär Bauer KG", address("Ringstraße", "5", "8010", "Graz"),
                "office@sanitaer-bauer.example.at", "+43 664 2345678", "5.00", true, "ATU23456789");
        // Inactive — for FR-23 inactive-partner testing (Phase 2).
        persistPartner("P-1003", "Baumarkt Weber e.U.", address("Industriezeile", "3", "6020", "Innsbruck"),
                "info@weber-baumarkt.example.at", "+43 512 3456789", "15.00", false, "ATU34567890");
    }

    private void seedCompanyProfile() {
        if (!shouldSeedCompanyProfile(CompanyProfile.count())) {
            company = CompanyProfile.find("order by id").firstResult();
            return;
        }
        CompanyProfile profile = new CompanyProfile();
        profile.businessName = "Huemer GmbH";
        profile.taxIdentifier = new BusinessTaxIdentifier("AT", BusinessTaxIdentifierType.VAT_ID, "ATU87654321");
        profile.tradeRegisterIdentifier = new TradeRegisterIdentifier("AT", TradeRegisterIdentifierType.GISA, "12345678");
        // Dev/test recipient of company order notices; on a deployment the company sets it in its profile.
        if (LaunchMode.current() != LaunchMode.NORMAL) {
            profile.orderNoticeEmail = "firma@example.test";
        }
        profile.persist();
        company = profile;
    }

    static boolean shouldSeedCompanyProfile(long profileCount) {
        return profileCount == 0;
    }

    // Every seed address is in Austria; the country part is fixed here.
    private Address address(String street, String houseNumber, String postalCode, String city) {
        return new Address(street + " " + houseNumber, postalCode, city, "Österreich");
    }

    private void persistPartner(String partnerNumber, String name, Address address, String email,
            String phone, String legacyCommissionPercent, boolean active, String taxIdentifierValue) {
        Partner partner = new Partner();
        partner.company = company;
        partner.partnerNumber = partnerNumber;
        // Demo person data (extend-partner-master-data). Company names stay: the tax-identifier
        // migration recognises the demo dataset by them.
        switch (partnerNumber) {
            case "P-1003" -> {
                partner.companyName = name;
                partner.salutation = Salutation.HERR;
                partner.titlePrefix = "Mag.";
                partner.firstName = "Peter";
                partner.lastName = "Weber";
                partner.titleSuffix = "MSc";
            }
            case "P-1002" -> {
                partner.companyName = name;
                partner.salutation = Salutation.FRAU;
                partner.firstName = "Maria";
                partner.lastName = "Bauer";
            }
            default -> {
                partner.companyName = name;
                partner.firstName = "Demo";
                partner.lastName = "Partner";
            }
        }
        partner.address = address;
        partner.taxIdentifier = new BusinessTaxIdentifier("AT", BusinessTaxIdentifierType.VAT_ID, taxIdentifierValue);
        partner.email = email;
        partner.phone = phone;
        // Legacy percentage column only (D11); commission comes from career levels and models.
        partner.commissionPercent = BigDecimal.ZERO;
        partner.active = active;
        partner.persist();
    }

    private void seedProducts() {
        persistProduct("Bohrmaschine Profi 750W", "89.90",
                "Schlagbohrmaschine mit 750 Watt, inkl. Koffer.", true, "Werkzeug",
                "/assets/products/werkzeug.svg");
        persistProduct("Akkuschrauber 18V Set", "129.00",
                "Akkuschrauber mit zwei Akkus und Ladegerät.", true, "Werkzeug",
                "/assets/products/werkzeug.svg");
        persistProduct("Malerpinsel-Set 5-teilig", "14.50",
                "Fünf Pinselgrößen für Innen- und Außenanstrich.", true, "Malerbedarf",
                "/assets/products/malerbedarf.svg");
        persistProduct("Silikon transparent 300ml", "6.90",
                "Sanitärsilikon, schimmelresistent.", true, "Baustoffe",
                "/assets/products/baustoffe.svg");
        persistProduct("Schutzhelm gelb", "12.30",
                "Bauhelm nach EN 397.", true, "Arbeitsschutz",
                "/assets/products/arbeitsschutz.svg");
        // Unavailable — for FR-24 (unavailable-product) testing (Phase 3).
        // Also the deliberate no-image product, exercising the thumbnail placeholder path.
        persistProduct("Wasserwaage 100cm", "24.90",
                "Aluminium-Wasserwaage, 3 Libellen.", false, "Werkzeug", null);
        persistProduct("Handschuhe Gr. L (Set 10 Paar)", "18.00",
                "Arbeitshandschuhe, beschichtet.", true, "Arbeitsschutz",
                "/assets/products/arbeitsschutz.svg");
        persistProduct("Kabeltrommel 25m", "39.90",
                "Kabeltrommel mit Überlastschutz.", true, "Elektro",
                "/assets/products/elektro.svg");
    }

    private void persistProduct(String name, String price, String description, boolean available,
            String category, String imageUrl) {
        Product product = new Product();
        product.company = company;
        product.name = name;
        // Demo master data (extend-article-master): net derived from the listed gross price, which
        // four decimals keep exact; numbers with leading zeros, some DE prices, PP/QP and groups.
        seededArticles++;
        product.setArticleNumber(String.format("%06d", 1000 + seededArticles));
        product.setNetPriceAt(ArticleTax.netFromGross(new BigDecimal(price), ArticleTax.DEFAULT_RATE),
                ArticleTax.DEFAULT_RATE);
        if ("Werkzeug".equals(category)) {
            product.netPriceDe = product.netPriceAt;
            product.taxRateDe = ArticleTax.normalized(BigDecimal.valueOf(19));
        }
        product.pp = product.netPriceAt.multiply(new BigDecimal("0.10")).setScale(2, RoundingMode.HALF_UP);
        product.qp = product.pp;
        product.productGroup = available ? ProductGroup.A : ProductGroup.E;
        product.specialistArea = demoSpecialistArea(category);
        product.description = description;
        product.available = available;
        if (category != null) {
            String normalized = CategoryNames.normalized(category);
            Category existing = Category.find("company = ?1 and normalizedName = ?2", company, normalized).firstResult();
            if (existing == null) {
                existing = new Category();
                existing.company = company;
                existing.name = category;
                existing.normalizedName = normalized;
                existing.active = true;
                existing.persist();
            }
            product.articleCategory = existing;
        }
        product.imageUrl = imageUrl;
        product.persist();
    }

    private int seededArticles;

    // Two generic Fachbereiche per demo company; articles of other categories have none.
    private SpecialistArea demoSpecialistArea(String category) {
        if (!"Werkzeug".equals(category) && !"Elektro".equals(category)) {
            return null;
        }
        String code = "Werkzeug".equals(category) ? "WZ" : "EL";
        SpecialistArea area = SpecialistArea.find("company = ?1 and code = ?2", company, code).firstResult();
        if (area == null) {
            area = new SpecialistArea();
            area.company = company;
            area.code = code;
            area.name = category;
            area.normalizedName = category.toLowerCase(java.util.Locale.ROOT);
            area.persist();
        }
        return area;
    }

    // Seeds the reusable image gallery with real, validator-passing raster images (see
    // DemoPngGenerator - pure JDK, no binary asset in the repo) and points one product
    // at an uploaded image via the actual upload path, so the internal-image reference
    // (Product.image / imageUrl = "/api/product-images/{id}") demos out of the box.
    // The other seed products keep their external frontend-asset imageUrl untouched;
    // "Wasserwaage 100cm" deliberately keeps no image at all (placeholder-path demo).
    private void seedProductImages() {
        ProductImageDto blau = productImageService.upload(company,
                DemoPngGenerator.solidColorPng(64, 64, 58, 90, 120), "Standardbild Blau.png");
        productImageService.upload(company,
                DemoPngGenerator.solidColorPng(64, 64, 90, 140, 90), "Standardbild Grün.png");

        Product akkuschrauber = product("Akkuschrauber 18V Set");
        akkuschrauber.image = ProductImage.findById(blau.id());
        akkuschrauber.imageUrl = blau.url();
    }

    // A few enabled products for "partner-demo" (PARTNER-DEMO) so the enabled-products
    // view (product-enablement spec) has demo data out of the box.
    private void seedEnablements() {
        Partner partnerDemo = Partner.find("partnerNumber", "PARTNER-DEMO").firstResult();
        for (String productName : List.of("Bohrmaschine Profi 750W", "Akkuschrauber 18V Set", "Schutzhelm gelb")) {
            Product product = Product.find("name", productName).firstResult();
            ProductEnablement enablement = new ProductEnablement();
            enablement.partner = partnerDemo;
            enablement.product = product;
            enablement.persist();
        }
    }

    // Historical orders so the dashboards, charts, and settlement demo with real
    // data out of the box (dashboards aggregate orders client-side, and orders
    // otherwise all carry today's date). Dev/test only, like the rest of this seed.
    // Demo career levels, commission models and rates (dev/demo only, like the orders): tests start
    // with the migrated "Stufe 1" and no rates. The values are invented demo data, not company rules.
    private void seedCareer() {
        CareerLevel first = level(1, "Stufe 1", "0");
        CareerLevel second = level(2, "Stufe 2", "500");
        CommissionModel tools = model("WERKZEUG", "Werkzeug");
        CommissionModel accessories = model("ZUBEHOER", "Zubehör");
        // Device-like own-discount threshold (partner-own-order demo, invented value like PHYSIOTRON).
        tools.ownDiscountThresholdPp = new BigDecimal("15000.00");
        rate(first, tools, "10", "5");
        rate(first, accessories, "5", "3").ownDiscountPercent = new BigDecimal("8.00");
        rate(second, tools, "12", "6");
        rate(second, accessories, "7", "4");
        for (Product product : Product.<Product>list("company", company)) {
            String category = product.articleCategory == null ? "" : product.articleCategory.name;
            // Elektro stays without model to show "keines".
            product.commissionModel = switch (category) {
                case "Werkzeug" -> tools;
                case "Elektro" -> null;
                default -> accessories;
            };
        }
        Partner.<Partner>list("company", company).forEach(partner -> at.papo.partnerportal.career.CareerService.record(
                partner, first, at.papo.partnerportal.career.PartnerLevelChange.Cause.START, null, "system"));
    }

    private CareerLevel level(int rank, String name, String threshold) {
        CareerLevel level = new CareerLevel();
        level.company = company;
        level.rank = rank;
        level.name = name;
        level.normalizedName = name.toLowerCase(java.util.Locale.ROOT);
        level.qpThreshold = new BigDecimal(threshold).setScale(2);
        level.updatedBy = "demo-seed";
        level.persist();
        return level;
    }

    private CommissionModel model(String code, String name) {
        CommissionModel model = new CommissionModel();
        model.company = company;
        model.code = code;
        model.name = name;
        model.persist();
        return model;
    }

    private static CareerLevelRate rate(CareerLevel level, CommissionModel model, String sales, String bonus) {
        CareerLevelRate rate = new CareerLevelRate();
        rate.level = level;
        rate.commissionModel = model;
        rate.salesPercent = new BigDecimal(sales).setScale(2);
        rate.trainingBonusPercent = new BigDecimal(bonus).setScale(2);
        rate.updatedBy = "demo-seed";
        rate.persist();
        return rate;
    }

    private void seedOrders() {
        seedCareer();
        Partner p1 = Partner.find("partnerNumber", "PARTNER-DEMO").firstResult();
        Partner p2 = Partner.find("partnerNumber", "P-1002").firstResult();
        Partner p3 = Partner.find("partnerNumber", "P-1003").firstResult();

        // Kunde names mirror Tobias's dashboard mockup. Scoped to the creating partner. Complete
        // master data (add-customer-master-data): company customers with contact person, one
        // customer with a different delivery address in Germany.
        Kunde fischer = company(persistKunde(p1, Salutation.HERR, "Franz", "Fischer", "office@fischer-gmbh.example.at",
                "+43 732 111111", customerAddress("Marktplatz 1", "4020", "Linz")), "Fischer GmbH");
        Kunde berger = persistKunde(p1, Salutation.FRAU, "Anna", "Berger", "anna.berger@example.at",
                "+43 660 2222222", customerAddress("Lindengasse 8", "4040", "Linz"));
        Kunde mueller = persistKunde(p1, Salutation.HERR, "Max", "Müller", "max.mueller@example.at",
                "+43 664 3333333", customerAddress("Bahnhofstraße 22", "4600", "Wels"));
        mueller.deliveryAddress = new Address("Ludwigstraße 5", "94032", "Passau", "DE");
        Kunde hofer = persistKunde(p1, Salutation.HERR, "Thomas", "Hofer", "thomas.hofer@example.at",
                "+43 732 444444", customerAddress("Feldweg 3", "4030", "Linz"));
        Kunde koller = persistKunde(p1, Salutation.FRAU, "Sabine", "Koller", "sabine.koller@example.at",
                "+43 7612 55555", customerAddress("Seestraße 14", "4810", "Gmunden"));
        Kunde gruber = company(persistKunde(p2, Salutation.HERR, "Josef", "Gruber", "office@gruber-soehne.example.at",
                "+43 316 666666", customerAddress("Industriestraße 7", "8010", "Graz")), "Gruber & Söhne GmbH");
        Kunde steiner = persistKunde(p2, Salutation.FRAU, "Julia", "Steiner", "julia.steiner@example.at",
                "+43 316 777777", customerAddress("Murgasse 5", "8020", "Graz"));
        Kunde leitner = company(persistKunde(p3, Salutation.FRAU, "Lisa", "Leitner", "office@leitner-vertrieb.example.at",
                "+43 512 888888", customerAddress("Dorfplatz 2", "6020", "Innsbruck")), "Leitner Vertrieb GmbH");

        // DOI demo (add-customer-double-opt-in D12): one customer waiting for confirmation and one
        // expired; both stay without orders. A confirmation link only exists for new creations.
        Kunde wartet = persistKunde(p1, Salutation.FRAU, "Wilma", "Wartet", "wilma.wartet@example.at",
                "+43 732 999999", customerAddress("Neue Gasse 4", "4020", "Linz"));
        wartet.doiStatus = DoiStatus.OFFEN;
        wartet.doiDeadline = Instant.now().plus(Duration.ofDays(10));
        // Expired: only type, name and e-mail are left (customer-double-opt-in partial deletion).
        Kunde abgelaufen = persistKunde(p1, null, "Albert", "Abgelaufen", "albert.abgelaufen@example.at", null, null);
        abgelaufen.language = null;
        abgelaufen.doiStatus = DoiStatus.ABGELAUFEN;
        abgelaufen.doiExpiredAt = Instant.now().minus(Duration.ofDays(2));

        Product bohr = product("Bohrmaschine Profi 750W");
        Product akku = product("Akkuschrauber 18V Set");
        Product pinsel = product("Malerpinsel-Set 5-teilig");
        Product silikon = product("Silikon transparent 300ml");
        Product helm = product("Schutzhelm gelb");
        Product handschuh = product("Handschuhe Gr. L (Set 10 Paar)");
        Product kabel = product("Kabeltrommel 25m");

        // PARTNER-DEMO (partner-demo): spread over ~5 months, mostly fulfilled, mixed Kunden.
        order(p1, fischer, 158, OrderStatus.FULFILLED, line(akku, 2), line(bohr, 1));
        order(p1, mueller, 142, OrderStatus.FULFILLED, line(kabel, 3));
        order(p1, koller, 120, OrderStatus.FULFILLED, line(helm, 5), line(handschuh, 5));
        order(p1, berger, 111, OrderStatus.FULFILLED, line(bohr, 2));
        order(p1, fischer, 96, OrderStatus.FULFILLED, line(akku, 4));
        order(p1, hofer, 88, OrderStatus.FULFILLED, line(kabel, 2), line(helm, 3));
        order(p1, mueller, 74, OrderStatus.FULFILLED, line(akku, 1), line(handschuh, 2));
        order(p1, fischer, 63, OrderStatus.FULFILLED, line(bohr, 3));
        order(p1, berger, 51, OrderStatus.FULFILLED, line(kabel, 4));
        order(p1, koller, 40, OrderStatus.FULFILLED, line(helm, 8));
        order(p1, fischer, 28, OrderStatus.FULFILLED, line(akku, 2), line(bohr, 1));
        order(p1, hofer, 16, OrderStatus.REVIEWED, line(kabel, 2));
        order(p1, mueller, 9, OrderStatus.REVIEWED, line(handschuh, 4));
        order(p1, berger, 4, OrderStatus.SUBMITTED, line(bohr, 1));
        seedOwnPurchase(p1, handschuh);
        order(p1, fischer, 1, OrderStatus.SUBMITTED, line(akku, 1));

        // P-1002: fewer, for company-side variety.
        order(p2, gruber, 130, OrderStatus.FULFILLED, line(silikon, 20));
        order(p2, steiner, 97, OrderStatus.FULFILLED, line(pinsel, 10), line(silikon, 12));
        order(p2, gruber, 55, OrderStatus.FULFILLED, line(silikon, 30));
        order(p2, steiner, 22, OrderStatus.REVIEWED, line(pinsel, 6));

        // P-1003 (inactive): a couple of older fulfilled orders.
        order(p3, leitner, 140, OrderStatus.FULFILLED, line(kabel, 5));
        order(p3, leitner, 70, OrderStatus.FULFILLED, line(bohr, 2), line(helm, 4));
    }

    // Every demo customer has an e-mail (mandatory since the DOI), so order confirmations reach
    // Mailpit locally; example.at addresses never reach a real inbox.
    private Kunde persistKunde(Partner owner, Salutation salutation, String firstName, String lastName, String email,
            String phone, Address address) {
        Kunde kunde = new Kunde();
        kunde.ownerPartner = owner;
        kunde.customerType = CustomerType.PRIVAT;
        kunde.salutation = salutation;
        kunde.firstName = firstName;
        kunde.lastName = lastName;
        kunde.email = email;
        kunde.phone = phone;
        kunde.language = CustomerLanguage.DE;
        kunde.address = address;
        kunde.createdAt = Instant.now();
        // Seeded portal customers count as confirmed; not legacy, they are demo data of the DOI stage.
        kunde.doiStatus = DoiStatus.BESTAETIGT;
        kunde.doiConfirmedAt = Instant.now();
        kunde.persist();
        return kunde;
    }

    private static Kunde company(Kunde kunde, String companyName) {
        kunde.customerType = CustomerType.FIRMA;
        kunde.companyName = companyName;
        return kunde;
    }

    // Portal customer addresses store the country as ISO code (add-customer-master-data D2).
    private static Address customerAddress(String street, String postalCode, String city) {
        return new Address(street, postalCode, city, "AT");
    }

    // Enabled and released shop of partner-demo with a live "Kontakt" page carrying the inquiry form,
    // so the shop-inquiries flow (article link, form, inbox) works after every dev restart.
    // The other demo partners stay without webshop enablement (add-shop-enablement 1.6).
    private void seedDemoShop() {
        Partner partner = Partner.find("partnerNumber", "PARTNER-DEMO").firstResult();
        PartnerShop shop = new PartnerShop();
        shop.partner = partner;
        shop.kennung = ShopKennung.suggest(partner.displayName(), kennung -> PartnerShop.count("kennung", kennung) > 0);
        shop.createdAt = Instant.now();
        shop.enabledAt = shop.createdAt;
        shop.enabledBy = "company-demo";
        shop.releasedAt = shop.createdAt;
        shop.persist();
        shopPageService.ensureDefaults(shop);

        ShopPage kontakt = shopPageService.createFreePage(shop, "Kontakt", "kontakt");
        kontakt.draftContent = """
                {"blocks": [
                  {"id": "%s", "type": "heading-text", "config": {"heading": "Kontakt",
                    "text": "Wir sind gerne für Sie da. Schreiben Sie uns Ihre Frage zu einem Artikel.",
                    "spacing": "large"}},
                  {"id": "%s", "type": "inquiry-form", "config": {"heading": "Ihre Anfrage",
                    "text": "Wir melden uns so bald wie möglich bei Ihnen.", "spacing": "large"}}
                ]}""".formatted(UUID.randomUUID(), UUID.randomUUID());
        shopPageService.setOnline(kontakt, true);
        shopPublicationService.publish(partner, shop.draftRevision);
    }

    // Shop reviews to look at after every dev restart (add-shop-change-review Migration Plan):
    // Sanitär Bauer with an open full review, Baumarkt Weber online with an open change, and a
    // rejected change of partner-demo, whose reason the partner sees.
    private void seedShopReviews() {
        Partner bauer = Partner.find("partnerNumber", "P-1002").firstResult();
        enableShop(bauer, null);
        shopReviewService.publish(bauer, shop(bauer).draftRevision, "partner-bauer");

        Partner weber = Partner.find("partnerNumber", "P-1003").firstResult();
        enableShop(weber, Instant.now());
        changePrimary(weber, "#7A2E3A");
        shopReviewService.publish(weber, shop(weber).draftRevision, "partner-weber");

        Partner demo = Partner.find("partnerNumber", "PARTNER-DEMO").firstResult();
        changePrimary(demo, "#A4005A");
        ShopReviewDtos.PublishResult submitted = shopReviewService.publish(demo, shop(demo).draftRevision, "partner-demo");
        ShopSnapshot snapshot = ShopSnapshot.find("shop = ?1 and kind = ?2", shop(demo), ShopSnapshot.Kind.SUBMITTED)
                .firstResult();
        shopReviewService.reject(demo.company, submitted.reviewId(), snapshot.id,
                "Bitte die Hauptfarbe an unsere Hausfarbe anpassen.", "company-demo");
    }

    // endkundenshop-basic-mode: company-demo stays Advanced (partners design freely); Testfirma
    // Zwei uses Basic, and its partner gets a released shop to see the reduced builder.
    private void seedShopPermissions() {
        Partner zwei = Partner.find("partnerNumber", "Z-0001").firstResult();
        if (zwei == null) {
            return;
        }
        shopSettingsService.usePreset(zwei.company, ShopPermissions.Preset.BASIC, "company-zwei");
        enableShop(zwei, Instant.now());
        shop(zwei).enabledBy = "company-zwei";
    }

    private void enableShop(Partner partner, Instant releasedAt) {
        PartnerShop shop = new PartnerShop();
        shop.partner = partner;
        shop.kennung = ShopKennung.suggest(partner.displayName(), kennung -> PartnerShop.count("kennung", kennung) > 0);
        shop.createdAt = Instant.now();
        shop.enabledAt = shop.createdAt;
        shop.enabledBy = "company-demo";
        shop.releasedAt = releasedAt;
        shop.persist();
        shopPageService.ensureDefaults(shop);
    }

    private static PartnerShop shop(Partner partner) {
        return PartnerShop.find("partner", partner).firstResult();
    }

    private void changePrimary(Partner partner, String colour) {
        ShopThemeDto theme = shopEditorService.theme(partner);
        ObjectNode draft = theme.draft().deepCopy();
        ((ObjectNode) draft.get("colors")).put("primary", colour);
        shopEditorService.saveThemeDraft(partner, new ShopEditorRequests.ThemeDraft(draft, theme.version()));
    }

    // A few trainings of partner-demo on the seeded Fachbereiche (add-partner-training-model 1.6):
    // "WZ" with a recent repetition (crown), "EL" with an old basic training only.
    private void seedTrainings() {
        Partner partner = Partner.find("partnerNumber", "PARTNER-DEMO").firstResult();
        LocalDate today = LocalDate.now();
        training(partner, "WZ", PartnerTraining.Kind.GRUNDSCHULUNG, today.minusDays(400));
        training(partner, "WZ", PartnerTraining.Kind.WIEDERHOLUNG, today.minusDays(30));
        training(partner, "EL", PartnerTraining.Kind.GRUNDSCHULUNG, today.minusDays(200));
        Product article = Product.find("company = ?1 and specialistArea.code = ?2 order by id",
                partner.company, "WZ").firstResult();
        article.qualifiesOwnership = true;
        PartnerOwnership ownership = new PartnerOwnership();
        ownership.company = partner.company;
        ownership.partner = partner;
        ownership.product = article;
        ownership.specialistArea = article.specialistArea;
        ownership.since = today.minusDays(30);
        ownership.proofReference = "DEMO-BELEG";
        ownership.createdBy = "demo-seed";
        ownership.persist();
    }

    private void training(Partner partner, String areaCode, PartnerTraining.Kind kind, LocalDate trainedOn) {
        PartnerTraining training = new PartnerTraining();
        training.company = partner.company;
        training.partner = partner;
        training.specialistArea = SpecialistArea.find("company = ?1 and code = ?2", partner.company, areaCode)
                .firstResult();
        training.kind = kind;
        training.trainedOn = trainedOn;
        training.createdBy = "demo-seed";
        training.persist();
    }

    // Own purchase of PARTNER-DEMO (partner-own-order): start value with history and one fulfilled
    // own order with the accessories override of 8 %. Dev/demo only, invented values.
    private void seedOwnPurchase(Partner partner, Product article) {
        at.papo.partnerportal.partner.PartnerOwnPurchaseStartChange change =
                new at.papo.partnerportal.partner.PartnerOwnPurchaseStartChange();
        change.company = partner.company;
        change.partner = partner;
        change.previousPp = BigDecimal.ZERO.setScale(2);
        change.newPp = new BigDecimal("12000.00");
        change.reason = "Eigenkäufe vor dem Portal (Demo)";
        change.changedBy = "demo-seed";
        change.persist();
        partner.ownPurchaseStartPp = change.newPp;
        order(partner, ownCustomerService.sync(partner), 30, OrderStatus.FULFILLED, line(article, 2));
    }

    private Product product(String name) {
        return Product.find("name", name).firstResult();
    }

    private record OrderLine(Product product, int quantity) {}

    private OrderLine line(Product product, int quantity) {
        return new OrderLine(product, quantity);
    }

    private void order(Partner partner, Kunde kunde, int daysAgo, OrderStatus status, OrderLine... lines) {
        Order order = new Order();
        order.partner = partner;
        order.kunde = kunde;
        order.orderDate = LocalDate.now().minusDays(daysAgo);
        order.status = status;
        order.snapshotCustomer(kunde);
        boolean own = kunde.origin == at.papo.partnerportal.customer.KundeOrigin.SELF;
        order.purpose = own ? at.papo.partnerportal.order.OrderPurpose.OWN : at.papo.partnerportal.order.OrderPurpose.CUSTOMER;
        // Seed history stays in zone AT like orders from before the zone rule; not every seed
        // article has a DE price (Müller delivers to Passau).
        order.priceZone = PriceZone.AT;

        for (OrderLine l : lines) {
            OrderItem item = new OrderItem();
            item.order = order;
            item.product = l.product();
            item.quantity = l.quantity();
            item.snapshot(l.product(), order.priceZone);
            if (own) {
                // Seeded own order: the rate the real flow would resolve (no threshold on accessories).
                item.applyOwnDiscount(l.product().commissionModel == null ? BigDecimal.ZERO.setScale(2)
                        : CareerLevelRate.<CareerLevelRate>find("level = ?1 and commissionModel = ?2",
                                partner.careerLevel, l.product().commissionModel).firstResultOptional()
                                .map(at.papo.partnerportal.career.CareerService::ownDiscountPercent)
                                .orElse(BigDecimal.ZERO.setScale(2)));
            }
            order.items.add(item);
        }
        order.applyTotalsFromItems();
        order.persist();

        // Movements are booked at order creation in the real flow — mirror that so settlement
        // and commission views have data for the seeded orders.
        commissionService.bookOrder(order, partner);
    }
}
