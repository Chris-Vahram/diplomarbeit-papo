package at.papo.partnerportal.product;

import at.papo.partnerportal.common.ApiException;

import java.util.Locale;
import java.util.regex.Pattern;

// Visible article number (BMD article number, extend-article-master D4). Without a BMD sample the
// pattern below is an assumption; it is the single place to adjust. Case and leading zeros are
// kept, uniqueness uses the upper-case key.
public final class ArticleNumbers {

    public static final String RESERVED_PREFIX = "PAPO-";
    public static final String DUPLICATE_MESSAGE = "Diese Artikelnummer ist bereits vergeben.";
    public static final String INVALID_MESSAGE =
            "Artikelnummer: nur Buchstaben, Ziffern, Bindestrich, Punkt und Schrägstrich, höchstens 30 Zeichen.";
    public static final String RESERVED_MESSAGE = "Das Präfix PAPO- ist für vorläufige Nummern reserviert.";
    public static final String MISSING_MESSAGE = "Artikelnummer fehlt";

    private static final Pattern ALLOWED = Pattern.compile("[A-Za-z0-9./-]{1,30}");

    private ArticleNumbers() {
    }

    // Trimmed number or an error message (null = valid); shared by form and import.
    public static String problem(String raw) {
        String number = trimmed(raw);
        if (number == null) {
            return MISSING_MESSAGE;
        }
        if (!ALLOWED.matcher(number).matches()) {
            return INVALID_MESSAGE;
        }
        if (isPlaceholder(number)) {
            return RESERVED_MESSAGE;
        }
        return null;
    }

    public static String canonical(String raw) {
        String problem = problem(raw);
        if (problem != null) {
            throw new ApiException(400, problem.equals(MISSING_MESSAGE) ? "Artikelnummer ist erforderlich." : problem);
        }
        return trimmed(raw);
    }

    public static String normalized(String number) {
        return number.trim().toUpperCase(Locale.ROOT);
    }

    public static boolean isPlaceholder(String number) {
        return number != null && normalized(number).startsWith(RESERVED_PREFIX);
    }

    public static String placeholder(long id) {
        return RESERVED_PREFIX + id;
    }

    // True when a flush failed on the per-company article-number unique constraint.
    public static boolean isNumberConflict(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            String message = cause.getMessage();
            if (message != null && message.contains("uk_product_company_article_number")) {
                return true;
            }
        }
        return false;
    }

    private static String trimmed(String raw) {
        return raw == null || raw.isBlank() ? null : raw.trim();
    }
}
