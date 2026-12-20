package at.papo.partnerportal.product;

import at.papo.partnerportal.training.PartnerOwnership;
import at.papo.partnerportal.business.CompanyProfile;
import at.papo.partnerportal.category.Category;
import at.papo.partnerportal.category.CategoryNames;
import at.papo.partnerportal.category.CategoryService;
import at.papo.partnerportal.category.SpecialistArea;
import at.papo.partnerportal.category.SpecialistAreaService;
import at.papo.partnerportal.commission.CommissionModelService;
import at.papo.partnerportal.common.ApiException;
import at.papo.partnerportal.security.CurrentCompany;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceException;
import jakarta.transaction.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.ArrayList;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@ApplicationScoped
public class ProductService {

    // Matches the internal serve reference a product's imageUrl gets set to when the company
    // uploads/picks an image ("/product-images/{id}", see ProductImageDto.from for why this
    // deliberately omits the "/api" prefix) - distinguishes an internal image reference from
    // a pasted external URL.
    private static final Pattern INTERNAL_IMAGE_URL = Pattern.compile("^/product-images/(\\d+)$");

    @Inject
    ProductImageService productImageService;

    @Inject
    CategoryService categoryService;

    @Inject
    SpecialistAreaService specialistAreaService;

    @Inject
    CommissionModelService commissionModelService;

    @Inject
    EntityManager entityManager;

    @Inject
    CurrentCompany currentCompany;

    public List<ProductDto> list() {
        return Product.<Product>find("select p from Product p left join fetch p.articleCategory"
                + " left join fetch p.specialistArea left join fetch p.commissionModel where p.company = ?1 order by p.id", currentCompany.resolve())
                .list().stream().map(ProductDto::from).toList();
    }

    public ProductDto get(Long id) {
        return ProductDto.from(findForReadOrThrow(id));
    }

    @Transactional
    public ProductDto create(ProductRequest request) {
        // Company row first (D4): serializes article-number writes with imports and catalog edits.
        specialistAreaService.lockCompany(currentCompany.resolve());
        Category category = categoryService.findForProductInput(request.categoryId(), request.category());
        List<Category> lockedCategories = categoryService.lockCategories(category == null
                ? List.of() : List.of(category.id));
        category = categoryService.lockedCategory(lockedCategories, category == null ? null : category.id);
        if (category != null && !category.active) {
            throw new ApiException(400, "Artikelkategorie ist deaktiviert.");
        }
        Product product = new Product();
        product.company = currentCompany.resolve();
        applyRequest(product, request, category);
        persistChecked(product);
        return ProductDto.from(product);
    }

    @Transactional
    public ProductDto update(Long id, ProductRequest request) {
        specialistAreaService.lockCompany(currentCompany.resolve());
        Product initial = findOrThrow(id);
        Long originalCategoryId = initial.articleCategory == null ? null : initial.articleCategory.id;
        Category requestedCategory = categoryService.findForProductInput(request.categoryId(), request.category());
        List<Long> categoryIds = new ArrayList<>();
        if (originalCategoryId != null) {
            categoryIds.add(originalCategoryId);
        }
        if (requestedCategory != null) {
            categoryIds.add(requestedCategory.id);
        }
        List<Category> lockedCategories = categoryService.lockCategories(categoryIds);
        Product product = lockProduct(id);
        Long currentCategoryId = product.articleCategory == null ? null : product.articleCategory.id;
        if (!Objects.equals(originalCategoryId, currentCategoryId)) {
            throw new ApiException(409, "Artikel wurde zwischenzeitlich geändert. Bitte erneut laden.");
        }
        Category category = requestedCategory == null ? null
                : categoryService.lockedCategory(lockedCategories, requestedCategory.id);
        if (request.categoryId() == null && request.category() != null && !request.category().isBlank()
                && !category.normalizedName.equals(CategoryNames.normalized(request.category()))) {
            throw new ApiException(400, "Artikelkategorie wurde zwischenzeitlich umbenannt.");
        }
        if (category != null && !category.active && !Objects.equals(category.id, currentCategoryId)) {
            throw new ApiException(400, "Artikelkategorie ist deaktiviert.");
        }
        Long previousArea = product.specialistArea == null ? null : product.specialistArea.id;
        boolean previouslyQualified = Boolean.TRUE.equals(product.qualifiesOwnership);
        applyRequest(product, request, category);
        persistChecked(product);
        Long currentArea = product.specialistArea == null ? null : product.specialistArea.id;
        if (!Objects.equals(previousArea, currentArea)
                || (previouslyQualified && !Boolean.TRUE.equals(product.qualifiesOwnership))) {
            PartnerOwnership.update("reviewRequiredAt = ?1 where company = ?2 and product = ?3 "
                    + "and endedOn is null and reviewRequiredAt is null", java.time.Instant.now(),
                    product.company, product);
        }
        return ProductDto.from(product);
    }

    private void applyRequest(Product product, ProductRequest request, Category category) {
        // A migrated article may keep its own placeholder until the real BMD number is known.
        boolean keepsPlaceholder = product.articleNumber != null && ArticleNumbers.isPlaceholder(product.articleNumber)
                && request.articleNumber() != null
                && ArticleNumbers.normalized(request.articleNumber()).equals(product.articleNumberNormalized);
        String number = keepsPlaceholder ? product.articleNumber : ArticleNumbers.canonical(request.articleNumber());
        if (Product.count("company = ?1 and articleNumberNormalized = ?2 and id <> ?3", product.company,
                ArticleNumbers.normalized(number), product.id == null ? -1L : product.id) > 0) {
            throw new ApiException(409, ArticleNumbers.DUPLICATE_MESSAGE);
        }
        product.setArticleNumber(number);
        product.name = request.name();
        BigDecimal rate = taxRate(request.taxRatePercent(), product.taxRatePercent);
        if (!ArticleTax.fits(request.netPrice(), rate)) {
            throw new ApiException(400, ArticleTax.TOO_LARGE_MESSAGE);
        }
        product.setNetPriceAt(request.netPrice(), rate);
        applyGermanZone(product, request.netPriceDe(), request.taxRateDe());
        product.pp = points(request.pp());
        product.qp = points(request.qp());
        product.productGroup = productGroup(request.productGroup());
        product.specialistArea = specialistAreaService.findForAssignment(product.company,
                request.specialistAreaId(), product.specialistArea);
        product.commissionModel = commissionModelService.findForAssignment(product.company,
                request.commissionModelId(), product.commissionModel);
        product.qualifiesOwnership = classification(request.qualifiesOwnership(), product.qualifiesOwnership);
        product.requiresInstruction = classification(request.requiresInstruction(), product.requiresInstruction);
        if (Boolean.TRUE.equals(product.qualifiesOwnership) && product.specialistArea == null) {
            throw new ApiException(400, "Qualifizierende Ware braucht einen Fachbereich.");
        }
        product.description = request.description();
        product.available = request.available() == null || request.available();
        product.articleCategory = category;
        applyImage(product, request.imageUrl());
    }

    private static Boolean classification(String choice, Boolean existing) {
        if (choice == null) return existing;
        return switch (choice) {
            case "OFFEN" -> null;
            case "JA" -> true;
            case "NEIN" -> false;
            default -> throw new ApiException(400, "Bitte Offen, Ja oder Nein wählen.");
        };
    }

    private static void applyGermanZone(Product product, BigDecimal net, BigDecimal rate) {
        if (net == null && rate == null) {
            product.netPriceDe = null;
            product.taxRateDe = null;
            return;
        }
        if (net == null || rate == null) {
            throw new ApiException(400, "Für Deutschland bitte Nettopreis und Steuersatz angeben.");
        }
        if (!ArticleTax.isAllowedDe(rate)) {
            throw new ApiException(400, ArticleTax.INVALID_RATE_MESSAGE);
        }
        if (!ArticleTax.fits(net, rate)) {
            throw new ApiException(400, ArticleTax.TOO_LARGE_MESSAGE);
        }
        product.netPriceDe = ArticleTax.normalizedNet(net);
        product.taxRateDe = ArticleTax.normalized(rate);
    }

    private static BigDecimal points(BigDecimal value) {
        if (value == null) {
            return BigDecimal.ZERO.setScale(2);
        }
        if (value.signum() < 0) {
            throw new ApiException(400, "PP und QP dürfen nicht negativ sein.");
        }
        if (value.compareTo(ArticleTax.MAX_AMOUNT) > 0) {
            throw new ApiException(400, ArticleTax.TOO_LARGE_MESSAGE);
        }
        return value.setScale(2, java.math.RoundingMode.HALF_UP);
    }

    static ProductGroup productGroup(String value) {
        try {
            return ProductGroup.valueOf(value == null ? "" : value.strip());
        } catch (IllegalArgumentException exception) {
            throw new ApiException(400, "Bitte eine Produktgruppe von A bis E wählen.");
        }
    }

    // The unique constraint is the last guard behind the locked existence check (D4).
    private void persistChecked(Product product) {
        try {
            if (!product.isPersistent()) {
                product.persist();
            }
            entityManager.flush();
        } catch (PersistenceException exception) {
            if (ArticleNumbers.isNumberConflict(exception)) {
                throw new ApiException(409, ArticleNumbers.DUPLICATE_MESSAGE);
            }
            throw exception;
        }
    }

    private static BigDecimal taxRate(BigDecimal requested, BigDecimal current) {
        if (requested == null) {
            return current != null ? current : ArticleTax.normalized(ArticleTax.DEFAULT_RATE);
        }
        if (!ArticleTax.isAllowed(requested)) {
            throw new ApiException(400, ArticleTax.INVALID_RATE_MESSAGE);
        }
        return ArticleTax.normalized(requested);
    }

    public void applyImage(Product product, String imageUrl) {
        if (imageUrl == null || imageUrl.isBlank()) {
            product.image = null;
            product.imageUrl = null;
            return;
        }
        Matcher matcher = INTERNAL_IMAGE_URL.matcher(imageUrl);
        if (matcher.matches()) {
            ProductImage image = productImageService.findOrThrow(product.company, Long.valueOf(matcher.group(1)));
            product.image = image;
            product.imageUrl = "/product-images/" + image.id;
        } else {
            product.image = null;
            product.imageUrl = imageUrl;
        }
    }

    Product findOrThrow(Long id) {
        Product product = Product.find("id = ?1 and company = ?2", id, currentCompany.resolve()).firstResult();
        if (product == null) {
            throw new ApiException(404, "Artikel nicht gefunden.");
        }
        return product;
    }

    private Product lockProduct(Long id) {
        Product product = Product.<Product>find("id = ?1 and company = ?2", id, currentCompany.resolve())
                .withLock(LockModeType.PESSIMISTIC_WRITE).firstResult();
        if (product == null) {
            throw new ApiException(404, "Artikel nicht gefunden.");
        }
        entityManager.refresh(product);
        return product;
    }

    private Product findForReadOrThrow(Long id) {
        Product product = Product.<Product>find(
                "select p from Product p left join fetch p.articleCategory left join fetch p.specialistArea left join fetch p.commissionModel"
                        + " where p.id = ?1 and p.company = ?2",
                id, currentCompany.resolve())
                .firstResult();
        if (product == null) {
            throw new ApiException(404, "Artikel nicht gefunden.");
        }
        return product;
    }
}
