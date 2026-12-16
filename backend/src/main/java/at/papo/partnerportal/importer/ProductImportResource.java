package at.papo.partnerportal.importer;

import at.papo.partnerportal.common.ApiException;
import at.papo.partnerportal.common.UploadLimits;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.jboss.resteasy.reactive.RestForm;
import org.jboss.resteasy.reactive.multipart.FileUpload;

import java.io.IOException;
import java.nio.file.Files;
import java.util.Map;

@Path("/api/company/import/products")
@RolesAllowed("company")
@Produces(MediaType.APPLICATION_JSON)
public class ProductImportResource {

    @Inject
    ImportService importService;

    @Inject
    ProductImportDefinition definition;

    @Inject
    ObjectMapper objectMapper;

    @GET
    @Path("/template")
    @Produces(ImportTemplate.XLSX)
    public Response template() {
        return ImportTemplate.download(ImportTemplate.build(definition.fields()), "PAPO-Importvorlage-Artikel.xlsx");
    }

    @POST
    @Path("/preview")
    @Consumes(MediaType.MULTIPART_FORM_DATA)
    public ImportPreviewDto preview(@RestForm("file") FileUpload file) throws IOException {
        UploadLimits.rejectIfLarger(file.uploadedFile(), UploadLimits.IMPORT_FILE_BYTES,
                "Importdatei ist zu groß (maximal 2 MiB erlaubt).");
        return importService.preview(definition, Files.readAllBytes(file.uploadedFile()), file.fileName());
    }

    @POST
    @Path("/commit")
    @Consumes(MediaType.MULTIPART_FORM_DATA)
    public ImportReportDto commit(@RestForm("file") FileUpload file, @RestForm("mapping") String mappingJson,
            @RestForm("priceType") String priceType) throws IOException {
        UploadLimits.rejectIfLarger(file.uploadedFile(), UploadLimits.IMPORT_FILE_BYTES,
                "Importdatei ist zu groß (maximal 2 MiB erlaubt).");
        Map<String, String> mapping = parseMapping(mappingJson);
        boolean grossPrices = grossPrices(priceType);
        String conflictingLabel = grossPrices ? "netto" : "brutto";
        if (mapping.entrySet().stream().anyMatch(entry -> ("price".equals(entry.getKey())
                || "priceDe".equals(entry.getKey())) && entry.getValue() != null
                && entry.getValue().toLowerCase(java.util.Locale.ROOT).contains(conflictingLabel))) {
            throw new ApiException(400, grossPrices
                    ? "Die Preisspalte ist als Nettopreis bezeichnet. Bitte „Nettopreise“ wählen."
                    : "Die Preisspalte ist als Bruttopreis bezeichnet. Bitte „Bruttopreise“ wählen.");
        }
        return importService.commit(definition, Files.readAllBytes(file.uploadedFile()), file.fileName(), mapping,
                row -> grossPrices ? definition.withNetPrices(row) : row);
    }

    // Price column content must be stated (data-import spec): NET is stored as is, GROSS is
    // converted to the net master value per row and zone.
    private static boolean grossPrices(String priceType) {
        if (priceType == null || priceType.isBlank()) {
            throw new ApiException(400, "Bitte angeben, ob die Preise netto oder brutto sind.");
        }
        if (priceType.equals("GROSS")) {
            return true;
        }
        if (priceType.equals("NET")) {
            return false;
        }
        throw new ApiException(400, "Preisart ist ungültig.");
    }

    private Map<String, String> parseMapping(String mappingJson) {
        try {
            return objectMapper.readValue(mappingJson, new TypeReference<Map<String, String>>() {
            });
        } catch (IOException e) {
            throw new ApiException(400, "Spaltenzuordnung ist ungültig.");
        }
    }
}
