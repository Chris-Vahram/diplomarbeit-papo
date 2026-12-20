package at.papo.partnerportal.shop;

import at.papo.partnerportal.business.CompanyProfile;
import com.fasterxml.jackson.databind.JsonNode;

import java.util.List;

// Generated shop navigation plus the fixed footer data. path is relative to /shop/<kennung>;
// the Startseite is the shop root (""). inquiryPath: first online page with an
// "Anfrageformular" block, so the article detail can link to it (null without one).
// contact: the partner as commercial contact person for the fixed legal footer (shop-legal spec);
// business contact only, never partner number, address or commission.
public record PublicNavigationDto(List<Item> items, List<Item> legal, String sellerName, String inquiryPath,
                                  Contact contact) {

    public record Contact(String name, String email, String phone) {
    }

    public record Item(String segment, String menuName, String path) {

        static Item from(ShopPage page) {
            return new Item(page.segment, page.menuName, page.slot == ShopPageSlot.HOME ? "" : page.segment);
        }

        static Item from(JsonNode page) {
            String segment = page.path("segment").asText();
            return new Item(segment, page.path("menuName").asText(),
                    ShopState.slot(page) == ShopPageSlot.HOME ? "" : segment);
        }
    }

    // state: the live snapshot for visitors, the assembled draft for the editor preview.
    static PublicNavigationDto of(PartnerShop shop, ShopState state, ShopPageService pageService) {
        CompanyProfile seller = shop.partner.company;
        return new PublicNavigationDto(
                state.navigation().stream().map(Item::from).toList(),
                pageService.legalPages(shop).stream().map(Item::from).toList(),
                seller == null ? null : seller.businessName,
                state.inquiryPage().map(page -> Item.from(page).path()).orElse(null),
                new Contact(shop.partner.displayName(), blankToNull(shop.partner.email), blankToNull(shop.partner.phone)));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
