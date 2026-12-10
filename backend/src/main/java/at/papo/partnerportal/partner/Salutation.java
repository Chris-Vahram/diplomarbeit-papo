package at.papo.partnerportal.partner;

import at.papo.partnerportal.common.ApiException;

import java.util.Locale;

// Anrede of a partner (extend-partner-master-data); optional.
public enum Salutation {
    HERR("Herr"), FRAU("Frau"), DIVERS("Divers");

    public final String label;

    Salutation(String label) {
        this.label = label;
    }

    // Accepts the enum name or the German label ("Frau", "frau"); blank = none.
    public static Salutation parse(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.strip().toUpperCase(Locale.ROOT);
        for (Salutation salutation : values()) {
            if (salutation.name().equals(normalized)) {
                return salutation;
            }
        }
        throw new ApiException(400, "Bitte eine gültige Anrede wählen.");
    }
}
