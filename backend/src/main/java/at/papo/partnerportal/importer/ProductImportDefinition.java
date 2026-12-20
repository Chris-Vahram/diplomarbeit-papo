package at.papo.partnerportal.importer;

import at.papo.partnerportal.category.Category;
import at.papo.partnerportal.category.CategoryNames;
import at.papo.partnerportal.category.CategoryService;
import at.papo.partnerportal.category.SpecialistArea;
import at.papo.partnerportal.category.SpecialistAreaService;
import at.papo.partnerportal.common.ApiException;
import at.papo.partnerportal.product.ArticleNumbers;
import at.papo.partnerportal.product.ArticleTax;
import at.papo.partnerportal.product.Product;
import at.papo.partnerportal.product.ProductGroup;
import at.papo.partnerportal.product.ProductImage;
import at.papo.partnerportal.security.CurrentCompany;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static at.papo.partnerportal.importer.ImportValueParsing.blankToNull;
import static at.papo.partnerportal.importer.ImportValueParsing.isBlank;
import static at.papo.partnerportal.importer.ImportValueParsing.parseBoolean;
import static at.papo.partnerportal.importer.ImportValueParsing.parseDecimal;

// Article import (data-import spec, extend-article-master D8): identity is the article number,
// prices are net master values (gross files are converted to four-decimal net per row and zone),
// create-only. The commit takes the company row lock first, like manual article saves.
@ApplicationScoped
public class ProductImportDefinition implements ImportDefinition {

    public static final String CONFLICT_MESSAGE =
            "Import abgebrochen: Eine Artikelnummer wurde gleichzeitig vergeben. Bitte erneut importieren.";

    @Inject
    CategoryService categoryService;

    @Inject
    SpecialistAreaService specialistAreaService;

    @Inject
    CurrentCompany currentCompany;

    @Inject
    at.papo.partnerportal.product.ProductService productService;

    @Inject
    EntityManager entityManager;

    // Internal image reference as stored on products ("/product-images/{id}"); only images of
    // the importing company may be referenced (add-company-tenancy).
    private static final java.util.regex.Pattern INTERNAL_IMAGE_URL =
            java.util.regex.Pattern.compile("^/product-images/(\\d+)$");

    private static final List<ImportField> FIELDS = List.of(
            new ImportField("articleNumber", "Artikelnummer", true,
                    List.of("artikelnummer", "artikelnr", "art nr", "artnr", "bmd nummer", "nummer", "article number"),
                    "BMD-Artikelnummer, eindeutig je Firma; führende Nullen bleiben erhalten. Vorhandene Nummern werden nicht importiert.", "000123"),
            new ImportField("name", "Name", true, List.of("artikel", "artikelname", "bezeichnung", "produktname"),
                    "Artikelbezeichnung.", "Beispielartikel"),
            new ImportField("price", "Preis AT", true,
                    List.of("price", "preis", "preis at", "nettopreis", "nettopreis at", "preis netto", "preis brutto", "verkaufspreis"),
                    "Nettopreis Österreich in Euro (bis 4 Nachkommastellen). Nur bei Auswahl „Bruttopreise“ im Import ist der Bruttopreis gemeint.", "249,1667"),
            new ImportField("taxRate", "Steuersatz AT (%)", false,
                    List.of("ust", "ust satz", "mwst", "mwst satz", "steuersatz", "steuer", "tax rate", "ust at", "mwst at"),
                    "Steuersatz Österreich: 20, 13, 10 oder 0; leer = 20.", "20"),
            new ImportField("priceDe", "Preis DE", false, List.of("preis de", "nettopreis de"),
                    "Nettopreis Deutschland in Euro; nur zusammen mit Steuersatz DE.", "251,2605"),
            new ImportField("taxRateDe", "Steuersatz DE (%)", false, List.of("ust de", "mwst de", "steuersatz de"),
                    "Steuersatz Deutschland: 19, 7 oder 0; nur zusammen mit Preis DE.", "19"),
            new ImportField("pp", "PP", false, List.of("provisionspunkte"),
                    "Provisionspunkte, Zahl ≥ 0; leer = 0.", "25"),
            new ImportField("qp", "QP", false, List.of("qualifikationspunkte"),
                    "Qualifikationspunkte, Zahl ≥ 0; leer = 0.", "25"),
            new ImportField("productGroup", "Produktgruppe", true, List.of("gruppe", "product group"),
                    "Produktgruppe A, B, C, D oder E.", "A"),
            new ImportField("specialistArea", "Fachbereich (Kürzel)", false, List.of("fachbereich"),
                    "Kürzel eines aktiven Fachbereichs der Firma.", "EL"),
            new ImportField("description", "Beschreibung", false, List.of("description", "text"),
                    "Beschreibungstext.", "Kurzbeschreibung des Artikels"),
            new ImportField("available", "Verfügbar", false, List.of("verfuegbar", "status", "aktiv"),
                    "ja oder nein; leer = ja.", "ja"),
            new ImportField("category", "Kategorie", false, List.of("kategorie", "warengruppe", "category"),
                    "Name einer aktiven Artikelkategorie der Firma.", "Zubehör"),
            new ImportField("imageUrl", "Bild-URL", false, List.of("bild", "image", "foto"),
                    "Interner Bildverweis (/product-images/…) oder leer.", ""),
            new ImportField("qualifiesOwnership", "Besitz qualifiziert", false, List.of("besitz qualifiziert"),
                    "Offen, Ja oder Nein; leer = Offen. Ja benötigt einen aktiven Fachbereich.", "Offen"),
            new ImportField("requiresInstruction", "Einschulung erforderlich", false, List.of("einschulung erforderlich"),
                    "Offen, Ja oder Nein; leer = Offen.", "Offen")
    );

    @Override
    public List<ImportField> fields() {
        return FIELDS;
    }

    @Override
    public void prepare(List<Map<String, String>> mappedRows) {
        // Company row first (D4): serializes with manual saves, catalog edits and other imports.
        specialistAreaService.lockCompany(currentCompany.resolve());
        java.util.Set<Long> categoryIds = new java.util.HashSet<>();
        for (Map<String, String> mappedValues : mappedRows) {
            String normalizedName = normalizedCategory(mappedValues.get("category"));
            if (normalizedName == null) {
                continue;
            }
            Category category = Category.find("company = ?1 and normalizedName = ?2", currentCompany.resolve(), normalizedName).firstResult();
            if (category != null) {
                categoryIds.add(category.id);
            }
        }
        categoryService.lockCategories(categoryIds);
    }

    @Override
    public List<String> validateRow(Map<String, String> mappedValues) {
        List<String> errors = new ArrayList<>();
        String numberProblem = ArticleNumbers.problem(mappedValues.get("articleNumber"));
        if (numberProblem != null) {
            errors.add(numberProblem);
        }
        if (isBlank(mappedValues.get("name"))) {
            errors.add("Name fehlt.");
        }
        validatePrice(mappedValues.get("price"), "Preis", true, errors);
        String taxRate = mappedValues.get("taxRate");
        if (!isBlank(taxRate) && taxRate(taxRate) == null) {
            errors.add("Steuersatz \"" + taxRate.trim() + "\" ist ungültig (erlaubt: 20, 13, 10 oder 0 %).");
        }
        String priceDe = mappedValues.get("priceDe");
        String taxRateDe = mappedValues.get("taxRateDe");
        validatePrice(priceDe, "Preis DE", false, errors);
        if (!isBlank(taxRateDe) && taxRateDe(taxRateDe) == null) {
            errors.add("Steuersatz DE \"" + taxRateDe.trim() + "\" ist ungültig (erlaubt: 19, 7 oder 0 %).");
        }
        if (isBlank(priceDe) != isBlank(taxRateDe)) {
            errors.add("Für Deutschland bitte Nettopreis und Steuersatz angeben.");
        }
        validatePoints(mappedValues.get("pp"), "PP", errors);
        validatePoints(mappedValues.get("qp"), "QP", errors);
        validateSize(mappedValues.get("price"), rateOrNull(taxRate, true), "Preis", errors);
        validateSize(priceDe, isBlank(taxRateDe) ? null : taxRateDe(taxRateDe), "Preis DE", errors);
        if (productGroup(mappedValues.get("productGroup")) == null) {
            errors.add("Bitte eine Produktgruppe von A bis E wählen.");
        }
        String available = mappedValues.get("available");
        if (!isBlank(available) && parseBoolean(available) == null) {
            errors.add("Verfügbar muss ja/nein bzw. true/false sein.");
        }
        Boolean qualifies = validateClassification(mappedValues.get("qualifiesOwnership"), "Besitz qualifiziert", errors);
        validateClassification(mappedValues.get("requiresInstruction"), "Einschulung erforderlich", errors);
        if (Boolean.TRUE.equals(qualifies)
                && isBlank(mappedValues.get("specialistArea"))) {
            errors.add("Qualifizierende Ware braucht einen Fachbereich.");
        }
        return errors;
    }

    private static Boolean validateClassification(String value, String label, List<String> errors) {
        try {
            return classification(value);
        } catch (IllegalArgumentException exception) {
            errors.add(label + ": Bitte Offen, Ja oder Nein wählen.");
            return null;
        }
    }

    private static Boolean classification(String value) {
        if (isBlank(value)) return null;
        return switch (value.strip().toLowerCase(java.util.Locale.ROOT)) {
            case "offen" -> null;
            case "ja" -> true;
            case "nein" -> false;
            default -> throw new IllegalArgumentException("Invalid article classification");
        };
    }

    @Override
    public List<String> validatePreparedRow(Map<String, String> mappedValues) {
        java.util.regex.Matcher image = INTERNAL_IMAGE_URL.matcher(String.valueOf(blankToNull(mappedValues.get("imageUrl"))));
        if (image.matches() && ProductImage.count("id = ?1 and company = ?2",
                Long.valueOf(image.group(1)), currentCompany.resolve()) == 0) {
            return List.of("Bild nicht gefunden.");
        }
        String areaCode = blankToNull(mappedValues.get("specialistArea"));
        if (areaCode != null && specialistAreaService.findActiveByCode(currentCompany.resolve(), areaCode) == null) {
            return List.of("Fachbereich \"" + areaCode.strip() + "\" ist unbekannt oder deaktiviert.");
        }
        String normalizedName = normalizedCategory(mappedValues.get("category"));
        if (normalizedName == null) {
            return isBlank(mappedValues.get("category")) ? List.of() : List.of("Artikelkategorie ist ungültig.");
        }
        Category category = Category.find("company = ?1 and normalizedName = ?2", currentCompany.resolve(), normalizedName).firstResult();
        if (category == null) {
            return List.of("Artikelkategorie ist unbekannt.");
        }
        if (!category.active) {
            return List.of("Artikelkategorie ist deaktiviert.");
        }
        return List.of();
    }

    @Override
    public String identifierValue(Map<String, String> mappedValues) {
        return mappedValues.get("articleNumber") != null ? mappedValues.get("articleNumber").trim() : null;
    }

    @Override
    public String normalizedIdentifier(String identifierValue) {
        return ArticleNumbers.normalized(identifierValue);
    }

    @Override
    public boolean existsInDb(String identifierValue) {
        return Product.count("company = ?1 and articleNumberNormalized = ?2", currentCompany.resolve(),
                ArticleNumbers.normalized(identifierValue)) > 0;
    }

    @Override
    public String existsMessage() {
        return "Artikelnummer bereits vorhanden";
    }

    @Override
    public void persist(Map<String, String> mappedValues) {
        Product product = new Product();
        product.company = currentCompany.resolve();
        product.setArticleNumber(mappedValues.get("articleNumber").trim());
        product.name = mappedValues.get("name").trim();
        product.setNetPriceAt(parseDecimal(mappedValues.get("price")), rateOrDefault(mappedValues.get("taxRate")));
        if (!isBlank(mappedValues.get("priceDe"))) {
            product.netPriceDe = ArticleTax.normalizedNet(parseDecimal(mappedValues.get("priceDe")));
            product.taxRateDe = ArticleTax.normalized(taxRateDe(mappedValues.get("taxRateDe")));
        }
        product.pp = pointsOrZero(mappedValues.get("pp"));
        product.qp = pointsOrZero(mappedValues.get("qp"));
        product.productGroup = productGroup(mappedValues.get("productGroup"));
        String areaCode = blankToNull(mappedValues.get("specialistArea"));
        product.specialistArea = areaCode == null ? null
                : specialistAreaService.findActiveByCode(product.company, areaCode);
        product.qualifiesOwnership = classification(mappedValues.get("qualifiesOwnership"));
        product.requiresInstruction = classification(mappedValues.get("requiresInstruction"));
        product.description = blankToNull(mappedValues.get("description"));
        Boolean available = parseBoolean(mappedValues.get("available"));
        product.available = available == null || available;
        String categoryName = blankToNull(mappedValues.get("category"));
        product.articleCategory = categoryName == null ? null
                : Category.find("company = ?1 and normalizedName = ?2", product.company,
                        CategoryNames.normalized(categoryName)).firstResult();
        // Same binding as the article form: an internal reference also links the image entity,
        // which the public shop needs (add-import-template-and-export, Codex code review).
        productService.applyImage(product, blankToNull(mappedValues.get("imageUrl")));
        product.persist();
    }

    // The unique constraint is the last guard behind the locked checks: a conflict rolls the whole
    // commit back as one retryable error, never a partial import (data-import "Concurrent article imports").
    @Override
    public void afterPersist() {
        try {
            entityManager.flush();
        } catch (PersistenceException exception) {
            if (ArticleNumbers.isNumberConflict(exception)) {
                throw new ApiException(409, CONFLICT_MESSAGE);
            }
            throw exception;
        }
    }

    // Gross price columns: each zone is converted to the four-decimal net master value before
    // validation, so the stored gross equals the file value. Unparseable values stay unchanged.
    public Map<String, String> withNetPrices(Map<String, String> mappedValues) {
        convertToNet(mappedValues, "price", rateOrNull(mappedValues.get("taxRate"), true));
        convertToNet(mappedValues, "priceDe", isBlank(mappedValues.get("taxRateDe")) ? null
                : taxRateDe(mappedValues.get("taxRateDe")));
        return mappedValues;
    }

    private static void convertToNet(Map<String, String> mappedValues, String key, BigDecimal rate) {
        String price = mappedValues.get(key);
        if (isBlank(price) || rate == null) {
            return;
        }
        try {
            mappedValues.put(key, ArticleTax.netFromGross(parseDecimal(price), rate).toPlainString());
        } catch (NumberFormatException e) {
            // reported by validateRow
        }
    }

    private static void validatePrice(String value, String label, boolean required, List<String> errors) {
        if (isBlank(value)) {
            if (required) {
                errors.add(label + " fehlt.");
            }
            return;
        }
        try {
            if (parseDecimal(value).compareTo(BigDecimal.ZERO) < 0) {
                errors.add(label + " darf nicht negativ sein.");
            }
        } catch (NumberFormatException e) {
            errors.add(label + " ist keine gültige Zahl.");
        }
    }

    // Net price (after a gross conversion) and the derived gross must fit their columns.
    private static void validateSize(String value, BigDecimal rate, String label, List<String> errors) {
        if (isBlank(value) || rate == null) {
            return;
        }
        try {
            BigDecimal net = parseDecimal(value);
            if (net.signum() >= 0 && !ArticleTax.fits(net, rate)) {
                errors.add(label + ": " + ArticleTax.TOO_LARGE_MESSAGE);
            }
        } catch (NumberFormatException e) {
            // reported by validatePrice
        }
    }

    private static void validatePoints(String value, String label, List<String> errors) {
        if (isBlank(value)) {
            return;
        }
        try {
            BigDecimal points = parseDecimal(value);
            if (points.signum() < 0) {
                errors.add("PP und QP dürfen nicht negativ sein.");
            } else if (points.compareTo(ArticleTax.MAX_AMOUNT) > 0) {
                errors.add(label + ": " + ArticleTax.TOO_LARGE_MESSAGE);
            }
        } catch (NumberFormatException e) {
            errors.add(label + " ist keine gültige Zahl.");
        }
    }

    private static BigDecimal pointsOrZero(String value) {
        return isBlank(value) ? BigDecimal.ZERO.setScale(2)
                : parseDecimal(value).setScale(2, java.math.RoundingMode.HALF_UP);
    }

    private static ProductGroup productGroup(String value) {
        if (isBlank(value)) {
            return null;
        }
        try {
            return ProductGroup.valueOf(value.strip().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    private static BigDecimal rateOrDefault(String value) {
        return isBlank(value) ? ArticleTax.DEFAULT_RATE : taxRate(value);
    }

    private static BigDecimal rateOrNull(String value, boolean defaultWhenBlank) {
        return isBlank(value) ? (defaultWhenBlank ? ArticleTax.DEFAULT_RATE : null) : taxRate(value);
    }

    // Allowed rate or null; accepts "20", "20 %", "20,0".
    private static BigDecimal taxRate(String value) {
        try {
            BigDecimal rate = parseDecimal(value.replace("%", ""));
            return ArticleTax.isAllowed(rate) ? rate : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static BigDecimal taxRateDe(String value) {
        try {
            BigDecimal rate = parseDecimal(value.replace("%", ""));
            return ArticleTax.isAllowedDe(rate) ? rate : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String normalizedCategory(String value) {
        if (isBlank(value)) {
            return null;
        }
        try {
            return CategoryNames.normalized(value);
        } catch (RuntimeException exception) {
            return null;
        }
    }
}
