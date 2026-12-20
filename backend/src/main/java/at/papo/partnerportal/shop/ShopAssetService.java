package at.papo.partnerportal.shop;

import at.papo.partnerportal.common.ApiException;
import at.papo.partnerportal.common.UploadLimits;
import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.product.ProductImageValidator;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.LockModeType;
import jakarta.transaction.Transactional;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

// Partner-uploaded shop images (shop-assets spec): verified formats, 5 MB per file,
// 50 MB per shop, rights confirmation, and deletion only while no page uses the image.
@ApplicationScoped
public class ShopAssetService {

    public static final long QUOTA_BYTES = 50L * 1024 * 1024;
    static final int FILENAME_MAX_LENGTH = 255;
    static final String PREVIOUS_STATE = "Vorheriger Stand";

    @Inject
    PartnerShopService shopService;

    @Inject
    ShopPageService pageService;

    @Inject
    ShopResolver resolver;

    public ShopAssetListDto list(Partner partner) {
        PartnerShop shop = shopService.requireEnabled(partner);
        // Same rule as delete: the draft and both kept snapshots count as use.
        Map<Long, Set<String>> usage = usage(shop);
        List<ShopAssetDto> assets = ShopAsset.getEntityManager().createQuery(
                        "select new at.papo.partnerportal.shop.ShopAssetDto(a.id, a.filename, a.contentType, "
                                + "a.sizeBytes, a.uploadedAt) from ShopAsset a where a.shop = ?1 order by a.uploadedAt desc, a.id desc",
                        ShopAssetDto.class)
                .setParameter(1, shop)
                .getResultList().stream()
                .map(asset -> asset.withUsedOn(List.copyOf(usage.getOrDefault(asset.id(), Set.of()))))
                .toList();
        return new ShopAssetListDto(assets, usedBytes(shop), QUOTA_BYTES);
    }

    @Transactional
    public ShopAssetDto upload(Partner partner, byte[] data, String filename, boolean rightsConfirmed) {
        if (!rightsConfirmed) {
            throw new ApiException(400, "Bitte bestätigen Sie, dass Sie die Rechte an diesem Bild haben.");
        }
        if (data.length == 0) {
            throw new ApiException(400, "Die Datei ist leer.");
        }
        if (data.length > UploadLimits.SHOP_ASSET_BYTES) {
            throw new ApiException(413, "Das Bild ist zu groß (maximal 5 MB).");
        }
        String contentType = ProductImageValidator.sniffContentType(data);
        if (contentType == null) {
            throw new ApiException(400, "Bitte PNG, JPG oder WebP verwenden.");
        }
        PartnerShop shop = shopService.requireEnabled(partner);
        // Serialises uploads per shop, so two parallel uploads cannot both slip under the quota.
        PartnerShop.getEntityManager().lock(shop, LockModeType.PESSIMISTIC_WRITE);
        if (usedBytes(shop) + data.length > QUOTA_BYTES) {
            throw new ApiException(409, "Speicherplatz voll – bitte nicht verwendete Bilder löschen.");
        }
        ShopAsset asset = new ShopAsset();
        asset.shop = shop;
        asset.data = data;
        asset.contentType = contentType;
        asset.filename = cleanFilename(filename);
        asset.sizeBytes = data.length;
        asset.uploadedAt = Instant.now();
        asset.rightsConfirmed = true;
        asset.persist();
        return new ShopAssetDto(asset.id, asset.filename, asset.contentType, asset.sizeBytes, asset.uploadedAt);
    }

    // Bundled sample photo as the shop's own image (shop-templates "Bundled sample images"):
    // copied once per shop and found again by its file name, so applying several templates
    // never duplicates it. The licence (CC0) allows the use; the partner can replace or delete it.
    @Transactional
    public long sampleAsset(PartnerShop shop, ShopTemplateImage image, byte[] data) {
        String filename = "Beispielbild " + image.file();
        Optional<ShopAsset> existing = ShopAsset.<ShopAsset>find("shop = ?1 and filename = ?2", shop, filename)
                .firstResultOptional();
        if (existing.isPresent()) {
            return existing.get().id;
        }
        PartnerShop.getEntityManager().lock(shop, LockModeType.PESSIMISTIC_WRITE);
        if (usedBytes(shop) + data.length > QUOTA_BYTES) {
            throw new ApiException(409, "Speicherplatz voll – bitte nicht verwendete Bilder löschen.");
        }
        ShopAsset asset = new ShopAsset();
        asset.shop = shop;
        asset.data = data;
        asset.contentType = ProductImageValidator.sniffContentType(data);
        asset.filename = filename;
        asset.sizeBytes = data.length;
        asset.uploadedAt = Instant.now();
        asset.rightsConfirmed = true;
        asset.persist();
        return asset.id;
    }

    // The draft and the previous snapshot count as use too, so neither publishing nor
    // "Vorherigen Stand laden" can ever reference a missing image.
    @Transactional
    public void delete(Partner partner, long assetId) {
        PartnerShop shop = shopService.requireEnabled(partner);
        ShopAsset asset = own(shop, assetId);
        Set<String> pages = usage(shop).get(asset.id);
        if (pages != null) {
            if (pages.equals(Set.of(PREVIOUS_STATE))) {
                throw new ApiException(409, "Wird im vorherigen Stand verwendet.");
            }
            throw new ApiException(409, "Das Bild wird noch verwendet auf: " + String.join(", ", pages) + ".");
        }
        asset.delete();
    }

    public ShopAsset find(Partner partner, long assetId) {
        return own(shopService.requireEnabled(partner), assetId);
    }

    // Review view of the company: any image of the reviewed shop (ShopReviewService scopes the shop).
    public ShopAsset reviewAsset(PartnerShop shop, long assetId) {
        return own(shop, assetId);
    }

    // Public only while an online page of the live snapshot shows it; drafts stay private.
    public Optional<ShopAsset> publicAsset(PartnerShop shop, long assetId) {
        if (!isPublished(shop, assetId)) {
            return Optional.empty();
        }
        return ShopAsset.<ShopAsset>find("id = ?1 and shop = ?2", assetId, shop).firstResultOptional();
    }

    private ShopAsset own(PartnerShop shop, long assetId) {
        return ShopAsset.<ShopAsset>find("id = ?1 and shop = ?2", assetId, shop).firstResultOptional()
                .orElseThrow(() -> new ApiException(404, "Bild nicht gefunden."));
    }

    private long usedBytes(PartnerShop shop) {
        Long sum = ShopAsset.getEntityManager()
                .createQuery("select sum(a.sizeBytes) from ShopAsset a where a.shop = ?1", Long.class)
                .setParameter(1, shop).getSingleResult();
        return sum == null ? 0 : sum;
    }

    // Asset id -> menu names of the pages using it in the draft, the live snapshot or the open
    // submission (add-shop-change-review: approval must never reference a missing image), or
    // PREVIOUS_STATE when only the previous snapshot uses it.
    Map<Long, Set<String>> usage(PartnerShop shop) {
        Map<Long, Set<String>> usage = new LinkedHashMap<>();
        for (ShopPage page : ShopPageService.designablePages(shop)) {
            collect(usage, pageService.parse(page.draftContent), page.menuName);
        }
        for (ShopSnapshot.Kind kind : List.of(ShopSnapshot.Kind.LIVE, ShopSnapshot.Kind.SUBMITTED)) {
            pageService.snapshot(shop, kind).ifPresent(state -> state.pages()
                    .forEach(page -> collect(usage, page, page.path("menuName").asText())));
        }
        pageService.snapshot(shop, ShopSnapshot.Kind.PREVIOUS).ifPresent(previous -> previous.pages()
                .forEach(page -> collect(usage, page, null)));
        return usage;
    }

    // label null = previous snapshot: counts only where nothing current uses the image.
    private static void collect(Map<Long, Set<String>> usage, JsonNode content, String label) {
        imageIds(content).forEach(id -> {
            if (label != null) {
                Set<String> labels = usage.computeIfAbsent(id, key -> new LinkedHashSet<>());
                labels.remove(PREVIOUS_STATE);
                labels.add(label);
            } else {
                usage.putIfAbsent(id, new LinkedHashSet<>(Set.of(PREVIOUS_STATE)));
            }
        });
    }

    private static List<Long> imageIds(JsonNode content) {
        return ShopBlockContent.values(content, ShopBlockField.Kind.IMAGE).stream()
                .filter(JsonNode::canConvertToExactIntegral)
                .map(JsonNode::asLong)
                .toList();
    }

    private boolean isPublished(PartnerShop shop, long assetId) {
        return pageService.snapshot(shop, ShopSnapshot.Kind.LIVE)
                .map(live -> resolver.visitorState(shop, live).onlinePages().stream().anyMatch(page -> imageIds(page).contains(assetId)))
                .orElse(false);
    }

    private static String cleanFilename(String filename) {
        String name = filename == null ? "" : filename.replaceAll(".*[/\\\\]", "").strip();
        if (name.isEmpty()) {
            return "bild";
        }
        return name.length() > FILENAME_MAX_LENGTH ? name.substring(0, FILENAME_MAX_LENGTH) : name;
    }
}
