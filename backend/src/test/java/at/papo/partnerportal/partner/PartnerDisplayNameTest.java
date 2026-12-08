package at.papo.partnerportal.partner;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

// partner-management "Partner display name".
class PartnerDisplayNameTest {

    private static Partner partner(String company, String prefix, String first, String last, String suffix) {
        Partner partner = new Partner();
        partner.companyName = company;
        partner.titlePrefix = prefix;
        partner.firstName = first;
        partner.lastName = last;
        partner.titleSuffix = suffix;
        return partner;
    }

    @Test
    void companyNameWins() {
        assertEquals("Elektro Huber GmbH", partner(" Elektro Huber GmbH ", null, "Hans", "Huber", null).displayName());
    }

    @Test
    void personWithTitles() {
        assertEquals("Dr. Eva Moser, MSc", partner(null, "Dr.", "Eva", "Moser", "MSc").displayName());
    }

    @Test
    void blankPartsAreSkipped() {
        assertEquals("Moser", partner("  ", " ", null, "Moser", "").displayName());
    }

    @Test
    void salutationParsing() {
        assertEquals(Salutation.FRAU, Salutation.parse("frau"));
        assertEquals(null, Salutation.parse(" "));
        assertThrows(at.papo.partnerportal.common.ApiException.class, () -> Salutation.parse("Dr."));
    }
}
