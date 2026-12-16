package at.papo.partnerportal.importer;

import at.papo.partnerportal.business.BusinessTaxIdentifierRequest;
import at.papo.partnerportal.business.BusinessTaxIdentifierType;
import at.papo.partnerportal.business.BusinessTaxIdentifierValidator;
import at.papo.partnerportal.common.Address;
import at.papo.partnerportal.common.ApiException;
import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.partner.Salutation;
import at.papo.partnerportal.partner.PartnerNumber;
import at.papo.partnerportal.security.CurrentCompany;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static at.papo.partnerportal.importer.ImportValueParsing.blankToNull;
import static at.papo.partnerportal.importer.ImportValueParsing.isBlank;
import static at.papo.partnerportal.importer.ImportValueParsing.parseBoolean;
import static at.papo.partnerportal.importer.ImportValueParsing.parseDecimal;

@ApplicationScoped
public class PartnerImportDefinition implements ImportDefinition {

    @Inject
    CurrentCompany currentCompany;

    @Inject
    BusinessTaxIdentifierValidator taxIdentifierValidator;

    private static final List<ImportField> FIELDS = List.of(
            new ImportField("partnerNumber", "Partnernummer", true,
                    List.of("partner nr", "partnernr", "nummer", "partner number", "kundennummer"),
                    "Eindeutige Partnernummer innerhalb der Firma. Bereits vorhandene Nummern werden nicht importiert.", "P-1004"),
            new ImportField("salutation", "Anrede", false, List.of("anrede", "salutation"),
                    "HERR, FRAU oder DIVERS; leer lassen, wenn keine Anrede.", "FRAU"),
            new ImportField("titlePrefix", "Titel vorne", false, List.of("titel", "titel vorne", "title"),
                    "Akademischer Titel vor dem Namen.", "Mag."),
            new ImportField("firstName", "Vorname", true, List.of("vorname", "first name"),
                    "Vorname der Kontaktperson.", "Anna"),
            new ImportField("lastName", "Nachname", true, List.of("nachname", "familienname", "last name"),
                    "Nachname der Kontaktperson.", "Huber"),
            new ImportField("titleSuffix", "Titel hinten", false, List.of("titel hinten", "titel nachgestellt"),
                    "Titel nach dem Namen.", "BSc"),
            new ImportField("companyName", "Firmenname", false, List.of("firma", "firmenname", "name", "partnername"),
                    "Firmenname; wenn gesetzt, wird er statt des Personennamens angezeigt.", "Elektro Huber GmbH"),
            new ImportField("street", "Straße und Hausnummer", true,
                    List.of("strasse", "straße", "adresse", "strasse und hausnummer", "straße und hausnummer"),
                    "Straße und Hausnummer in einem Feld.", "Hauptstraße 12/3"),
            new ImportField("postalCode", "PLZ", true, List.of("plz", "postleitzahl"),
                    "Postleitzahl.", "4020"),
            new ImportField("city", "Ort", true, List.of("stadt", "ort"),
                    "Ort.", "Linz"),
            new ImportField("country", "Land", true, List.of("land", "country"),
                    "Land als Text.", "Österreich"),
            new ImportField("taxCountry", "Steuerland", true,
                    List.of("steuerland", "tax country"),
                    "Zweistelliger ISO-Ländercode der Steueridentifikation.", "AT"),
            new ImportField("taxIdentifierType", "Steuerart", true,
                    List.of("steuerart", "tax type", "steueridentifikationstyp"),
                    "UID oder STEUERNUMMER (Steuernummer des Finanzamts, z. B. ohne UID).", "UID"),
            new ImportField("taxIdentifierValue", "Steueridentifikationswert", true,
                    List.of("steuernummer", "uid", "uid nummer", "tax id", "tax number"),
                    "UID-Nummer bzw. Steuernummer passend zur Steuerart.", "ATU12345678"),
            new ImportField("email", "E-Mail", false, List.of("email", "mail"),
                    "E-Mail-Adresse des Partners.", "office@beispiel.at"),
            new ImportField("phone", "Telefon", false, List.of("tel", "telefonnummer"),
                    "Telefonnummer.", "+43 732 123456"),
            new ImportField("commissionPercent", "Provision (%)", true,
                    List.of("provision", "commission", "prozent"),
                    "Provisionssatz in Prozent, Zahl mit Komma oder Punkt.", "10"),
            new ImportField("active", "Aktiv", false, List.of("status", "aktiviert"),
                    "ja oder nein; leer = ja.", "ja")
    );

    @Override
    public List<ImportField> fields() {
        return FIELDS;
    }

    @Override
    public List<String> validateRow(Map<String, String> mappedValues) {
        List<String> errors = new ArrayList<>();
        if (isBlank(mappedValues.get("partnerNumber"))) {
            errors.add("Partnernummer fehlt.");
        }
        if (isBlank(mappedValues.get("firstName"))) {
            errors.add("Vorname fehlt.");
        }
        if (isBlank(mappedValues.get("lastName"))) {
            errors.add("Nachname fehlt.");
        }
        try {
            Salutation.parse(mappedValues.get("salutation"));
        } catch (ApiException exception) {
            errors.add(exception.getMessage());
        }
        if (isBlank(mappedValues.get("street"))) {
            errors.add("Straße und Hausnummer fehlt.");
        }
        tooLong(mappedValues, "titlePrefix", "Titel vorne", 50, errors);
        tooLong(mappedValues, "titleSuffix", "Titel hinten", 50, errors);
        tooLong(mappedValues, "firstName", "Vorname", 255, errors);
        tooLong(mappedValues, "lastName", "Nachname", 255, errors);
        tooLong(mappedValues, "companyName", "Firmenname", 255, errors);
        tooLong(mappedValues, "street", "Straße und Hausnummer", 255, errors);
        if (isBlank(mappedValues.get("postalCode"))) {
            errors.add("PLZ fehlt.");
        }
        if (isBlank(mappedValues.get("city"))) {
            errors.add("Ort fehlt.");
        }
        if (isBlank(mappedValues.get("country"))) {
            errors.add("Land fehlt.");
        }

        if (isBlank(mappedValues.get("taxCountry")) || isBlank(mappedValues.get("taxIdentifierType"))
                || isBlank(mappedValues.get("taxIdentifierValue"))) {
            errors.add("Steueridentifikation muss vollständig angegeben werden.");
        } else {
            try {
                BusinessTaxIdentifierType type = BusinessTaxIdentifierType.fromImportValue(
                        mappedValues.get("taxIdentifierType"));
                taxIdentifierValidator.normalize(new BusinessTaxIdentifierRequest(
                        mappedValues.get("taxCountry"), type, mappedValues.get("taxIdentifierValue")));
            } catch (IllegalArgumentException e) {
                errors.add("Steuerart ist ungültig.");
            } catch (ApiException e) {
                errors.add(e.getMessage());
            }
        }

        String commissionPercent = mappedValues.get("commissionPercent");
        if (isBlank(commissionPercent)) {
            errors.add("Provision fehlt.");
        } else {
            try {
                BigDecimal commission = parseDecimal(commissionPercent);
                if (commission.compareTo(BigDecimal.ZERO) < 0) {
                    errors.add("Provision darf nicht negativ sein.");
                } else if (commission.compareTo(BigDecimal.valueOf(100)) > 0) {
                    errors.add("Provision darf 100% nicht überschreiten.");
                }
            } catch (NumberFormatException e) {
                errors.add("Provision ist keine gültige Zahl.");
            }
        }

        String active = mappedValues.get("active");
        if (!isBlank(active) && parseBoolean(active) == null) {
            errors.add("Aktiv muss ja/nein bzw. true/false sein.");
        }

        return errors;
    }

    @Override
    public String identifierValue(Map<String, String> mappedValues) {
        return mappedValues.get("partnerNumber") != null ? mappedValues.get("partnerNumber").trim() : null;
    }

    // Case-insensitive to match the in-file duplicate check (already lowercased)
    // and the product definition's lower(name) pattern. Locale.ROOT matches
    // PartnerNumber.canonicalize's case-folding (avoids the Turkish-I trap).
    @Override
    public boolean existsInDb(String identifierValue) {
        return Partner.count("company = ?1 and lower(partnerNumber) = ?2", currentCompany.resolve(),
                identifierValue.toLowerCase(Locale.ROOT)) > 0;
    }

    @Override
    public void persist(Map<String, String> mappedValues) {
        Partner partner = new Partner();
        partner.company = currentCompany.resolve();
        partner.partnerNumber = PartnerNumber.canonicalize(mappedValues.get("partnerNumber"));
        partner.salutation = Salutation.parse(mappedValues.get("salutation"));
        partner.titlePrefix = blankToNull(mappedValues.get("titlePrefix"));
        partner.firstName = mappedValues.get("firstName").trim();
        partner.lastName = mappedValues.get("lastName").trim();
        partner.titleSuffix = blankToNull(mappedValues.get("titleSuffix"));
        partner.companyName = blankToNull(mappedValues.get("companyName"));
        partner.address = new Address(mappedValues.get("street").trim(),
                mappedValues.get("postalCode").trim(), mappedValues.get("city").trim(),
                mappedValues.get("country").trim());
        partner.email = blankToNull(mappedValues.get("email"));
        partner.phone = blankToNull(mappedValues.get("phone"));
        BusinessTaxIdentifierType type = BusinessTaxIdentifierType.fromImportValue(
                mappedValues.get("taxIdentifierType"));
        partner.taxIdentifier = taxIdentifierValidator.normalize(new BusinessTaxIdentifierRequest(
                mappedValues.get("taxCountry"), type, mappedValues.get("taxIdentifierValue")));
        partner.commissionPercent = parseDecimal(mappedValues.get("commissionPercent"));
        Boolean active = parseBoolean(mappedValues.get("active"));
        partner.active = active == null || active;
        partner.persist();
    }

    private static void tooLong(Map<String, String> values, String key, String label, int max, List<String> errors) {
        String value = values.get(key);
        if (value != null && value.strip().length() > max) {
            errors.add(label + " darf höchstens " + max + " Zeichen lang sein.");
        }
    }
}
