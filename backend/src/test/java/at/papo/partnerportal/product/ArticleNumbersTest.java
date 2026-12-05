package at.papo.partnerportal.product;

import at.papo.partnerportal.common.ApiException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ArticleNumbersTest {

    @Test
    void keepsLeadingZerosAndCase() {
        assertEquals("000123", ArticleNumbers.canonical(" 000123 "));
        assertEquals("Ab-10/x.2", ArticleNumbers.canonical("Ab-10/x.2"));
    }

    @Test
    void normalizedKeyIsCaseInsensitive() {
        assertEquals(ArticleNumbers.normalized("ab-10"), ArticleNumbers.normalized("AB-10"));
        // Locale.ROOT: "i" stays "I" even under a Turkish default locale.
        assertEquals("ITEM-1", ArticleNumbers.normalized("item-1"));
    }

    @Test
    void rejectsInvalidCharactersAndLength() {
        assertEquals(ArticleNumbers.INVALID_MESSAGE, ArticleNumbers.problem("12 34"));
        assertEquals(ArticleNumbers.INVALID_MESSAGE, ArticleNumbers.problem("12_34"));
        assertNull(ArticleNumbers.problem("1".repeat(30)));
        assertEquals(ArticleNumbers.INVALID_MESSAGE, ArticleNumbers.problem("1".repeat(31)));
        assertEquals(ArticleNumbers.MISSING_MESSAGE, ArticleNumbers.problem("  "));
        assertThrows(ApiException.class, () -> ArticleNumbers.canonical(null));
    }

    @Test
    void reservedPrefixInAnyCase() {
        assertEquals(ArticleNumbers.RESERVED_MESSAGE, ArticleNumbers.problem("PAPO-7"));
        assertEquals(ArticleNumbers.RESERVED_MESSAGE, ArticleNumbers.problem("papo-7"));
        assertNull(ArticleNumbers.problem("PAPO7"));
        assertEquals("PAPO-1000000", ArticleNumbers.placeholder(1_000_000));
    }
}
