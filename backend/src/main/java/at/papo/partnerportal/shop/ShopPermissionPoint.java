package at.papo.partnerportal.shop;

import java.util.Optional;
import java.util.Set;

// Permission points of "Anpassungen durch Partner" (shop-permissions spec, endkundenshop-basic-mode
// Decision 2). Every block field, common layout field, block operation, theme field and page
// metadata field belongs to exactly one point; the assignment lives here as code and is checked by
// ShopPermissionPointTest. The frontend receives the resolved field lists from the server.
public enum ShopPermissionPoint {
    FORM("Gestaltungsstil", "Form der Abschnitte, Schaltflächen und Karten", ValueType.FORM),
    COLORS("Farben", "Die fünf Farben des Shops", ValueType.COLORS),
    FONTS("Schriften", "Schrift der Überschriften und des Fließtexts", ValueType.FONTS),
    BLOCK_COLORS("Farben je Abschnitt", "Eigene Farben für einzelne Abschnitte", ValueType.NONE),
    TEMPLATES("Vorlagen", "Vorlagen wählen und den Shop einrichten", ValueType.TEMPLATES),
    STRUCTURE("Struktur", "Abschnitte hinzufügen, verschieben, duplizieren und löschen", ValueType.NONE),
    LAYOUT("Layout", "Ausrichtung, Spalten, Größen, Abstände und Hintergründe", ValueType.NONE),
    TEXTS("Texte", "Überschriften, Texte und Beschriftungen", ValueType.NONE),
    IMAGES("Bilder", "Bilder, Logo und Bildbeschreibungen", ValueType.NONE),
    ARTICLES("Artikelauswahl", "Kategorie im Artikelraster und hervorgehobene Artikel", ValueType.NONE),
    CONTACT("Ansprechpartner", "Name, Funktion, E-Mail und Telefon im Abschnitt „Ansprechpartner“", ValueType.NONE),
    FREE_PAGES("Eigene Seiten", "Eigene Seiten anlegen, löschen und online schalten", ValueType.MAX_PAGES),
    NAVIGATION("Navigation", "Menünamen, Seitenadressen, Reihenfolge und Ziele von Schaltflächen", ValueType.NONE),
    SEO("SEO", "Titel und Beschreibung für Suchmaschinen", ValueType.NONE),
    INQUIRY_FORM("Anfrageformular", "Abschnitt „Anfrageformular“ einfügen oder entfernen", ValueType.ON_OFF);

    // What the company default of a point is (Decision 1). NONE: a fixed rule, not configurable.
    public enum ValueType { FORM, COLORS, FONTS, TEMPLATES, MAX_PAGES, ON_OFF, NONE }

    public final String label;
    public final String description;
    public final ValueType valueType;

    ShopPermissionPoint(String label, String description, ValueType valueType) {
        this.label = label;
        this.description = description;
        this.valueType = valueType;
    }

    // Contact data of the "Ansprechpartner" block; its heading and text are Texte.
    private static final Set<String> CONTACT_FIELDS = Set.of("name", "role", "email", "phone");

    // Point of one configuration field of a block type (own or ShopBlockField.COMMON).
    static ShopPermissionPoint ofBlockField(ShopBlockType type, ShopBlockField field) {
        if (type == ShopBlockType.CONTACT_PERSON && CONTACT_FIELDS.contains(field.name())) {
            return CONTACT;
        }
        if (field.name().equals("alt")) {
            return IMAGES;
        }
        return switch (field.kind()) {
            case TEXT -> TEXTS;
            case CHOICE, BOOLEAN -> LAYOUT;
            case IMAGE -> IMAGES;
            case CATEGORY, ARTICLES -> ARTICLES;
            case SEGMENT -> NAVIGATION;
            case COLORS -> BLOCK_COLORS;
        };
    }

    static Optional<ShopPermissionPoint> ofBlockField(String type, String field) {
        return ShopBlockType.byId(type).flatMap(known -> Optional.ofNullable(known.fields.get(field))
                .map(schema -> ofBlockField(known, schema)));
    }

    // Theme fields as ShopDiff names them: "form", "headingFont", "bodyFont", "colors.<role>".
    static Optional<ShopPermissionPoint> ofThemeField(String field) {
        if (field == null) {
            return Optional.empty();
        }
        if (field.equals("form")) {
            return Optional.of(FORM);
        }
        if (field.equals("headingFont") || field.equals("bodyFont")) {
            return Optional.of(FONTS);
        }
        return field.startsWith("colors.") ? Optional.of(COLORS) : Optional.empty();
    }

    // Page metadata fields of the shop state.
    static Optional<ShopPermissionPoint> ofPageField(String field) {
        return switch (field == null ? "" : field) {
            case "menuName", "segment", "position" -> Optional.of(NAVIGATION);
            case "seoTitle", "seoDescription" -> Optional.of(SEO);
            case "online" -> Optional.of(FREE_PAGES);
            default -> Optional.empty();
        };
    }

    // Point of one ShopDiff entry; empty = unassigned (the review policy then requires review).
    static Optional<ShopPermissionPoint> of(ShopDiff.Entry entry) {
        return switch (entry.area()) {
            case THEME -> ofThemeField(entry.field());
            case PAGE -> Optional.of(FREE_PAGES);
            case PAGE_META -> ofPageField(entry.field());
            case BLOCK -> {
                if (entry.field() != null) {
                    yield ofBlockField(entry.blockType(), entry.field());
                }
                // Adding or removing the inquiry form is its own point; moving it is structure.
                boolean inquiry = ShopBlockType.INQUIRY_FORM.id.equals(entry.blockType());
                yield Optional.of(inquiry && (entry.kind() == ShopDiff.Kind.ADDED || entry.kind() == ShopDiff.Kind.REMOVED)
                        ? INQUIRY_FORM : STRUCTURE);
            }
        };
    }
}
