package at.papo.partnerportal.shop;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

// shop-permissions "Field-to-point assignment": every field of the block schema, the theme and the
// page metadata belongs to exactly one point. A new field without assignment fails here.
class ShopPermissionPointTest {

    @Test
    void everyBlockThemeAndPageFieldHasAPoint() {
        List<String> unassigned = new ArrayList<>();
        for (ShopBlockType type : ShopBlockType.values()) {
            for (ShopBlockField field : type.fields.values()) {
                if (ShopPermissionPoint.ofBlockField(type.id, field.name()).isEmpty()) {
                    unassigned.add(type.id + "." + field.name());
                }
            }
        }
        for (ShopBlockField field : ShopBlockField.COMMON) {
            if (ShopPermissionPoint.ofBlockField(ShopBlockType.HERO.id, field.name()).isEmpty()) {
                unassigned.add("COMMON." + field.name());
            }
        }
        for (String field : ShopThemeValidator.FIELDS) {
            List<String> names = field.equals("colors")
                    ? ShopColors.ROLES.stream().map(role -> "colors." + role).toList() : List.of(field);
            names.stream().filter(name -> ShopPermissionPoint.ofThemeField(name).isEmpty()).forEach(unassigned::add);
        }
        for (String field : List.of("menuName", "segment", "position", "online", "seoTitle", "seoDescription")) {
            if (ShopPermissionPoint.ofPageField(field).isEmpty()) {
                unassigned.add("page." + field);
            }
        }
        assertEquals(List.of(), unassigned);
    }

    @Test
    void assignmentFollowsTheDesign() {
        assertEquals(ShopPermissionPoint.TEXTS, point("hero", "title"));
        assertEquals(ShopPermissionPoint.IMAGES, point("hero", "imageId"));
        assertEquals(ShopPermissionPoint.IMAGES, point("image", "alt"));
        assertEquals(ShopPermissionPoint.NAVIGATION, point("hero", "buttonPage"));
        assertEquals(ShopPermissionPoint.LAYOUT, point("hero", "align"));
        assertEquals(ShopPermissionPoint.LAYOUT, point("spacer", "divider"));
        assertEquals(ShopPermissionPoint.LAYOUT, point("heading-text", "spacing"));
        assertEquals(ShopPermissionPoint.BLOCK_COLORS, point("heading-text", "colors"));
        assertEquals(ShopPermissionPoint.ARTICLES, point("article-grid", "categoryId"));
        assertEquals(ShopPermissionPoint.ARTICLES, point("featured-articles", "articleIds"));
        assertEquals(ShopPermissionPoint.CONTACT, point("contact-person", "email"));
        assertEquals(ShopPermissionPoint.TEXTS, point("contact-person", "heading"));
        assertEquals(ShopPermissionPoint.COLORS, ShopPermissionPoint.ofThemeField("colors.accent").orElseThrow());
        assertEquals(ShopPermissionPoint.FONTS, ShopPermissionPoint.ofThemeField("bodyFont").orElseThrow());
        assertEquals(ShopPermissionPoint.FORM, ShopPermissionPoint.ofThemeField("form").orElseThrow());
    }

    @Test
    void blockOperationsAndInquiryForm() {
        assertEquals(ShopPermissionPoint.STRUCTURE, entry(ShopDiff.Kind.ADDED, "hero"));
        assertEquals(ShopPermissionPoint.STRUCTURE, entry(ShopDiff.Kind.MOVED, "inquiry-form"));
        assertEquals(ShopPermissionPoint.INQUIRY_FORM, entry(ShopDiff.Kind.ADDED, "inquiry-form"));
        assertEquals(ShopPermissionPoint.INQUIRY_FORM, entry(ShopDiff.Kind.REMOVED, "inquiry-form"));
        assertEquals(Optional.of(ShopPermissionPoint.FREE_PAGES), ShopPermissionPoint.of(new ShopDiff.Entry(
                ShopDiff.Area.PAGE, ShopDiff.Kind.ADDED, 1L, "Neu", "neu", null, null, null, null, "")));
    }

    @Test
    void unknownFieldHasNoPointAndNeedsReview() {
        ShopDiff.Entry unknown = new ShopDiff.Entry(ShopDiff.Area.BLOCK, ShopDiff.Kind.CHANGED, 1L, "Startseite",
                "startseite", "startseite", "b", "hero", "neuesFeld", "");
        assertTrue(ShopPermissionPoint.of(unknown).isEmpty());
        ShopPermissions everythingFree = ShopPermissions.advanced(ShopPermissionsTest.baseTheme());
        assertTrue(MatrixShopPermissionPolicy.mode(everythingFree, unknown).isEmpty());
    }

    private static ShopPermissionPoint point(String type, String field) {
        return ShopPermissionPoint.ofBlockField(type, field).orElseThrow();
    }

    private static ShopPermissionPoint entry(ShopDiff.Kind kind, String type) {
        return ShopPermissionPoint.of(new ShopDiff.Entry(ShopDiff.Area.BLOCK, kind, 1L, "Startseite", "startseite",
                "startseite", "b", type, null, "")).orElseThrow();
    }
}
