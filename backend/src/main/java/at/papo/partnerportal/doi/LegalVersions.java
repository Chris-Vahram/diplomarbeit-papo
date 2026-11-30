package at.papo.partnerportal.doi;

// Version marks recorded with an authorization (add-customer-double-opt-in D5). The authorization
// text lives in code; changing its wording requires a new AUTHORIZATION_TEXT_VERSION. Company
// texts are identified by a shortened SHA-256 of the text at the time of consent.
public final class LegalVersions {

    public static final String AUTHORIZATION_TEXT_VERSION = "2026-11-30";
    public static final String PLACEHOLDER = "PLATZHALTER";

    private LegalVersions() {
    }

    // Pflichtenheft §8.1; the frontend shows the same wording with the company name.
    public static String authorizationText(String companyName) {
        return "Ich bestätige, dass mich die betreffende Person ausdrücklich dazu beauftragt bzw. ermächtigt hat, "
                + "ihre Daten zur Registrierung bei " + companyName + " einzugeben und in ihrem Namen eine Bestellung "
                + "vorzubereiten bzw. durchzuführen.";
    }

    public static String of(String text) {
        if (text == null || text.isBlank()) {
            return PLACEHOLDER;
        }
        return DoiTokens.hash(text).substring(0, 12);
    }
}
