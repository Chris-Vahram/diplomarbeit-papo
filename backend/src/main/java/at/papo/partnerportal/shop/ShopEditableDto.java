package at.papo.partnerportal.shop;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// What the partner may change under the company's shop settings (shop-builder "Builder shows only
// permitted options", endkundenshop-basic-mode Decision 5). The builder renders only these
// controls; the server enforces the same matrix on every save. fields: per block type the
// configuration fields the partner may change; points: every point's mode; hasHidden: something
// is set by the company ("Weitere Gestaltung legt Ihr Unternehmen fest."); anyEditable: false =
// "Mein Webshop" offers no builder. placeholders: the partner's values for the builder preview.
public record ShopEditableDto(Map<String, String> points, Map<String, List<String>> fields, boolean structure,
                              boolean templates, boolean freePages, int freePagesMax, boolean navigation,
                              boolean seo, boolean inquiryForm, boolean form, boolean colors, boolean fonts,
                              boolean blockColors, boolean images, boolean hasHidden, boolean anyEditable,
                              Map<String, String> placeholders) {

    static ShopEditableDto of(ShopPermissions permissions, Map<String, String> placeholders) {
        Map<String, String> points = new LinkedHashMap<>();
        Arrays.stream(ShopPermissionPoint.values()).forEach(point -> points.put(point.name(), permissions.mode(point).name()));
        Map<String, List<String>> fields = new LinkedHashMap<>();
        for (ShopBlockType type : ShopBlockType.values()) {
            fields.put(type.id, type.fields.values().stream()
                    .filter(field -> permissions.editable(ShopPermissionPoint.ofBlockField(type, field)))
                    .map(ShopBlockField::name).sorted().toList());
        }
        boolean freePages = permissions.editable(ShopPermissionPoint.FREE_PAGES) && permissions.freePagesMax > 0;
        return new ShopEditableDto(points, fields, permissions.editable(ShopPermissionPoint.STRUCTURE),
                permissions.editable(ShopPermissionPoint.TEMPLATES), freePages, permissions.freePagesMax,
                permissions.editable(ShopPermissionPoint.NAVIGATION), permissions.editable(ShopPermissionPoint.SEO),
                permissions.editable(ShopPermissionPoint.INQUIRY_FORM), permissions.editable(ShopPermissionPoint.FORM),
                permissions.editable(ShopPermissionPoint.COLORS), permissions.editable(ShopPermissionPoint.FONTS),
                permissions.editable(ShopPermissionPoint.BLOCK_COLORS), permissions.editable(ShopPermissionPoint.IMAGES),
                permissions.anyLocked() || permissions.freePagesMax == 0,
                permissions.anyEditable(), placeholders);
    }
}
