package at.papo.partnerportal.doi;

import at.papo.partnerportal.business.CompanyProfile;

// Version marks recorded with an authorization (add-customer-double-opt-in D5). The authorization
// text lives in code; changing its wording requires a new AUTHORIZATION_TEXT_VERSION. Company
// texts are identified by a shortened SHA-256 of the text at the time of consent.
public final class LegalVersions {

    public static final String AUTHORIZATION_TEXT_VERSION = "2026-11-30";
    public static final String PLACEHOLDER = "PLATZHALTER";

    // Order confirmation (order-confirmation-with-legal-consent D2): one version for the notice and
    // all three checkbox texts. Changing any of them requires a new ORDER_NOTICE_TEXT_VERSION.
    public static final String ORDER_NOTICE_TEXT_VERSION = "2026-12-12";
    public static final String ORDER_NOTICE_TEXT = "Sie sind dabei, eine Bestellung an eine fremde Adresse zu tätigen. "
            + "Rechtlich ist das nur gestattet, wenn Sie das Einverständnis Ihres Kunden dafür haben. "
            + "Bitte überprüfen Sie vor dem Auslösen der Bestellung die Rechnungs- und Lieferanschrift "
            + "sowie den Inhalt der Bestellung.";
    public static final String ORDER_FOREIGN_ADDRESS_TEXT =
            "Ich bestätige, dass ich zur Bestellung an eine fremde Adresse berechtigt bin.";
    public static final String ORDER_WITHDRAWAL_TEXT = "Der Endkunde wurde über die Widerrufsbelehrung informiert.";
    public static final String ORDER_TERMS_TEXT = "Der Endkunde hat die AGB akzeptiert.";
    public static final String PLACEHOLDER_NOTICE =
            "Platzhalter – kein gültiger Rechtstext. Testbetrieb: Es wird keine echte Bestellung ausgelöst.";

    private LegalVersions() {
    }

    // Pflichtenheft §8.1; the frontend shows the same wording with the company name.
    public static String authorizationText(String companyName) {
        return "Ich bestätige, dass mich die betreffende Person ausdrücklich dazu beauftragt bzw. ermächtigt hat, "
                + "ihre Daten zur Registrierung bei " + companyName + " einzugeben und in ihrem Namen eine Bestellung "
                + "vorzubereiten bzw. durchzuführen.";
    }

    // Current versions of a company's texts; a partner without a company has placeholders only.
    public static String terms(CompanyProfile company) {
        return of(company == null ? null : company.legalAgb);
    }

    public static String withdrawal(CompanyProfile company) {
        return of(company == null ? null : company.legalWiderruf);
    }

    public static String of(String text) {
        if (text == null || text.isBlank()) {
            return PLACEHOLDER;
        }
        return DoiTokens.hash(text).substring(0, 12);
    }
}
