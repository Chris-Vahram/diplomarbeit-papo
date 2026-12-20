package at.papo.partnerportal.importer;

import at.papo.partnerportal.business.BusinessTaxIdentifierType;
import at.papo.partnerportal.partner.Partner;
import at.papo.partnerportal.product.Product;
import at.papo.partnerportal.security.CurrentCompany;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.core.Response;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Partner/article export in import format (add-import-template-and-export D3): same workbook as the
// template, so headers map automatically and an edited copy can be imported (create-only).
@ApplicationScoped
public class MasterDataExport {

    @Inject
    CurrentCompany currentCompany;

    @Inject
    PartnerImportDefinition partnerImport;

    @Inject
    ProductImportDefinition productImport;

    static final ImportField CAREER_LEVEL = new ImportField("careerLevel", "Karrierestufe", false, List.of(),
            "Nur zur Information, wird beim Import nicht gelesen.", "Stufe 1");

    public Response partners() {
        List<Map<String, String>> rows = Partner.<Partner>list("company = ?1 order by partnerNumber",
                currentCompany.resolve()).stream().map(MasterDataExport::partnerRow).toList();
        // The career level column is informative only; the partner import does not read it.
        List<ImportField> columns = new java.util.ArrayList<>(partnerImport.fields());
        columns.add(CAREER_LEVEL);
        return ImportTemplate.download(ImportTemplate.build(columns, Map.of(), rows), "PAPO-Partner.xlsx");
    }

    public Response products() {
        List<Map<String, String>> rows = Product.<Product>list("company = ?1 order by articleNumberNormalized",
                currentCompany.resolve()).stream().map(MasterDataExport::productRow).toList();
        // Prices are net master values; a net-labelled column cannot be imported as gross.
        return ImportTemplate.download(ImportTemplate.build(productImport.fields(),
                Map.of("price", "Nettopreis AT", "priceDe", "Nettopreis DE"), rows), "PAPO-Artikel.xlsx");
    }

    private static Map<String, String> partnerRow(Partner p) {
        Map<String, String> v = new HashMap<>();
        v.put("partnerNumber", p.partnerNumber);
        v.put("salutation", p.salutation == null ? null : p.salutation.name());
        v.put("titlePrefix", p.titlePrefix);
        v.put("firstName", p.firstName);
        v.put("lastName", p.lastName);
        v.put("titleSuffix", p.titleSuffix);
        v.put("companyName", p.companyName);
        if (p.address != null) {
            v.put("street", p.address.street);
            v.put("postalCode", p.address.postalCode);
            v.put("city", p.address.city);
            v.put("country", p.address.country);
        }
        if (p.taxIdentifier != null && p.taxIdentifier.type != null) {
            v.put("taxCountry", p.taxIdentifier.country);
            v.put("taxIdentifierType", p.taxIdentifier.type == BusinessTaxIdentifierType.VAT_ID ? "UID" : "STEUERNUMMER");
            v.put("taxIdentifierValue", p.taxIdentifier.value);
        }
        v.put("email", p.email);
        v.put("phone", p.phone);
        v.put(CAREER_LEVEL.key(), p.careerLevel == null ? null : p.careerLevel.name);
        v.put("active", p.active ? "ja" : "nein");
        return v;
    }

    private static Map<String, String> productRow(Product a) {
        Map<String, String> v = new HashMap<>();
        v.put("articleNumber", a.articleNumber);
        v.put("name", a.name);
        v.put("price", decimal(a.netPriceAt));
        v.put("taxRate", number(a.taxRatePercent));
        v.put("priceDe", decimal(a.netPriceDe));
        v.put("taxRateDe", number(a.taxRateDe));
        v.put("pp", number(a.pp));
        v.put("qp", number(a.qp));
        v.put("productGroup", a.productGroup == null ? null : a.productGroup.name());
        v.put("specialistArea", a.specialistArea == null ? null : a.specialistArea.code);
        v.put("description", a.description);
        v.put("available", a.available ? "ja" : "nein");
        v.put("category", a.articleCategory == null ? null : a.articleCategory.name);
        v.put("imageUrl", a.imageUrl);
        v.put("qualifiesOwnership", classification(a.qualifiesOwnership));
        v.put("requiresInstruction", classification(a.requiresInstruction));
        return v;
    }

    private static String classification(Boolean value) {
        return value == null ? "Offen" : value ? "Ja" : "Nein";
    }

    // Decimal comma, scale kept (net prices keep their four decimals).
    private static String decimal(BigDecimal value) {
        return value == null ? null : value.toPlainString().replace('.', ',');
    }

    private static String number(BigDecimal value) {
        return value == null ? null : decimal(value.stripTrailingZeros());
    }
}
