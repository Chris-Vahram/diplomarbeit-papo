package at.papo.partnerportal.shop;

import at.papo.partnerportal.support.TestCompanies;
import at.papo.partnerportal.business.BusinessTaxIdentifier;
import at.papo.partnerportal.business.BusinessTaxIdentifierType;
import at.papo.partnerportal.common.Address;
import at.papo.partnerportal.common.ApiException;
import at.papo.partnerportal.partner.Partner;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@QuarkusTest
class ShopPageServiceTest {

    @Inject
    PartnerShopService shopService;

    @Inject
    ShopPageService pageService;

    private long createShop() {
        return QuarkusTransaction.requiringNew().call(() -> {
            Partner partner = new Partner();
            partner.company = TestCompanies.one();
            partner.partnerNumber = "PAGE-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            partner.companyName = "Seiten Test " + partner.partnerNumber;
            partner.commissionPercent = new BigDecimal("10.00");
            partner.address = new Address("Teststraße 1", "4020", "Linz", "Österreich");
            partner.taxIdentifier = new BusinessTaxIdentifier("AT", BusinessTaxIdentifierType.VAT_ID, "ATU12345675");
            partner.persist();
            return partner.id;
        });
    }

    private PartnerShop shop(long partnerId) {
        return TestShops.enabled(shopService, Partner.findById(partnerId));
    }

    private ShopPage page(long partnerId, ShopPageSlot slot) {
        return ShopPage.find("shop = ?1 and slot = ?2", shop(partnerId), slot).firstResult();
    }

    @Test
    void newShopGetsOnlineMandatoryPagesReservedSystemPagesThemeAndLiveSnapshot() {
        long partnerId = createShop();
        QuarkusTransaction.requiringNew().run(() -> {
            PartnerShop shop = shop(partnerId);
            List<ShopPage> pages = ShopPage.list("shop", shop);
            assertEquals(ShopPageSlot.values().length, pages.size());
            for (ShopPage page : pages) {
                if (page.kind == ShopPageKind.MANDATORY) {
                    assertTrue(page.online, page.segment);
                    assertNotNull(page.draftContent);
                } else {
                    assertEquals(ShopPageKind.SYSTEM, page.kind);
                    assertNull(page.draftContent);
                }
            }
            // The first live state equals the draft (shop-pages "New shop gets mandatory pages").
            ShopState live = pageService.live(shop);
            assertTrue(live.sameAs(pageService.draftState(shop)));
            assertEquals(pageService.parse(pageService.theme(shop).draftTheme), live.theme());
            assertEquals(List.of("startseite", "artikel"),
                    live.navigation().stream().map(page -> page.path("segment").asText()).toList());
            assertFalse(ShopSnapshot.of(shop, ShopSnapshot.Kind.PREVIOUS).isPresent());
        });
    }

    @Test
    void ensureDefaultsIsIdempotent() {
        long partnerId = createShop();
        QuarkusTransaction.requiringNew().run(() -> {
            PartnerShop shop = shop(partnerId);
            pageService.ensureDefaults(shop);
            pageService.ensureDefaults(shop);
            assertEquals(ShopPageSlot.values().length, ShopPage.count("shop", shop));
            assertEquals(1, ShopTheme.count("shop", shop));
            assertEquals(1, ShopSnapshot.count("shop", shop));
        });
    }

    // Rejections roll their transaction back, so each one runs in its own.
    private static String rejection(Runnable action) {
        RuntimeException thrown = assertThrows(RuntimeException.class,
                () -> QuarkusTransaction.requiringNew().run(action));
        for (Throwable cause = thrown; cause != null; cause = cause.getCause()) {
            if (cause instanceof ApiException api) {
                return api.getMessage();
            }
        }
        throw new AssertionError("Expected ApiException", thrown);
    }

    private static void tx(Runnable action) {
        QuarkusTransaction.requiringNew().run(action);
    }

    private ShopPage segment(long partnerId, String segment) {
        return ShopPage.find("shop = ?1 and segment = ?2", shop(partnerId), segment).firstResult();
    }

    @Test
    void mandatoryAndSystemPagesCannotBeRemoved() {
        long partnerId = createShop();
        assertEquals("Pflichtseiten können nicht entfernt werden.",
                rejection(() -> pageService.setOnline(page(partnerId, ShopPageSlot.HOME), false)));
        assertEquals("Pflichtseiten können nicht entfernt werden.",
                rejection(() -> pageService.delete(page(partnerId, ShopPageSlot.HOME))));
        rejection(() -> pageService.delete(page(partnerId, ShopPageSlot.IMPRESSUM)));
        assertEquals("Systemseiten sind nicht gestaltbar.",
                rejection(() -> pageService.setOnline(page(partnerId, ShopPageSlot.CART), true)));
        tx(() -> assertTrue(page(partnerId, ShopPageSlot.HOME).online));
    }

    @Test
    void atMostSixPagesOnline() {
        long partnerId = createShop();
        tx(() -> {
            for (int i = 1; i <= 3; i++) {
                pageService.setOnline(pageService.createFreePage(shop(partnerId), "Seite " + i, "seite-" + i), true);
            }
            pageService.createFreePage(shop(partnerId), "Seite 4", "seite-4");
        });
        assertEquals("Es können höchstens 6 Seiten gleichzeitig online sein.",
                rejection(() -> pageService.setOnline(segment(partnerId, "seite-4"), true)));
        tx(() -> {
            // Marking an online page online again is not a new online page.
            pageService.setOnline(page(partnerId, ShopPageSlot.HOME), true);
            // Taking a free page offline frees a place.
            pageService.setOnline(segment(partnerId, "seite-1"), false);
            assertTrue(pageService.setOnline(segment(partnerId, "seite-4"), true).online);
        });
    }

    @Test
    void atMostTwentyPagesIncludingDrafts() {
        long partnerId = createShop();
        tx(() -> {
            for (int i = 1; i <= 17; i++) {
                pageService.createFreePage(shop(partnerId), "Entwurf " + i, "entwurf-" + i);
            }
        });
        assertEquals("Ein Shop kann höchstens 20 Seiten haben.",
                rejection(() -> pageService.createFreePage(shop(partnerId), "Zu viel", "zu-viel")));
        // System pages do not count: 3 mandatory + 17 free = 20.
        tx(() -> assertEquals(20, ShopPage.count("shop = ?1 and kind <> ?2", shop(partnerId), ShopPageKind.SYSTEM)));
    }

    @Test
    void freePageSegmentMustBeValidAndUnique() {
        long partnerId = createShop();
        rejection(() -> pageService.createFreePage(shop(partnerId), "Über uns", "Über uns"));
        assertEquals("Diese Seitenadresse ist im Shop bereits vergeben.",
                rejection(() -> pageService.createFreePage(shop(partnerId), "Korb", "warenkorb")));
        rejection(() -> pageService.createFreePage(shop(partnerId), "Artikel 2", "artikel"));
    }

    private static String heroLinkingTo(String segment) {
        return "{\"blocks\":[{\"id\":\"" + UUID.randomUUID() + "\",\"type\":\"hero\","
                + "\"config\":{\"title\":\"x\",\"buttonLabel\":\"Los\",\"buttonPage\":\"" + segment + "\"}}]}";
    }

    @Test
    void ensureDefaultsDoesNotRevalidateExistingPages() {
        long partnerId = createShop();
        tx(() -> {
            // Existing draft now invalid (e.g. article disabled since) and one slot missing.
            page(partnerId, ShopPageSlot.HOME).draftContent = heroLinkingTo("gibt-es-nicht");
            page(partnerId, ShopPageSlot.WIDERRUF).delete();
        });
        tx(() -> pageService.ensureDefaults(shop(partnerId)));
        tx(() -> assertNotNull(page(partnerId, ShopPageSlot.WIDERRUF)));
    }
}
