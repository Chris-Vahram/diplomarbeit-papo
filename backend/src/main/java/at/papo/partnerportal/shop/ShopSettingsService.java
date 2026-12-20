package at.papo.partnerportal.shop;

import at.papo.partnerportal.business.CompanyProfile;
import at.papo.partnerportal.common.ApiException;
import at.papo.partnerportal.mail.OrderEmailService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.LockModeType;
import jakarta.transaction.Transactional;

import java.time.Instant;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

// Company shop settings (shop-settings spec): read and save with revision check and audit row.
@ApplicationScoped
public class ShopSettingsService {

    static final String INVALID_ADDRESS = "Bitte eine gültige E-Mail-Adresse eingeben.";
    static final int MAX_RECIPIENTS = 5;
    static final int MAX_DAYS = 20;

    @Inject
    ObjectMapper objectMapper;

    @Inject
    ShopResolver resolver;

    @Inject
    ShopTemplateCatalog templateCatalog;

    public ShopSettingsDto get(CompanyProfile company) {
        return dto(ShopSettings.forCompany(company), company);
    }

    private ShopSettingsDto dto(ShopSettings settings, CompanyProfile company) {
        ShopPermissions permissions = resolver.permissions(settings);
        return new ShopSettingsDto(settings.reminderEnabled, settings.reminderAfterDays, settings.reminderRepeatDays,
                settings.recipients(), permissions.toJson(), permissions.preset().name(), affectedShops(company),
                options(), settings.revision, settings.updatedAt, settings.updatedBy);
    }

    // Enabled shops of the company: every one of them shows a saved default at once.
    static long affectedShops(CompanyProfile company) {
        return PartnerShop.count("partner.company = ?1 and enabledAt is not null and revokedAt is null", company);
    }

    private ShopSettingsDto.Options options() {
        List<ShopSettingsDto.Point> points = Arrays.stream(ShopPermissionPoint.values())
                .map(point -> new ShopSettingsDto.Point(point.name(), point.label, point.description, point.valueType.name()))
                .toList();
        Map<String, List<ShopSettingsDto.Choice>> templates = new LinkedHashMap<>();
        for (ShopPageSlot slot : ShopPermissions.TEMPLATE_SLOTS) {
            templates.put(slot.name(), templateCatalog.all().stream()
                    .filter(template -> ShopTemplateCatalog.slot(template) == slot)
                    .map(template -> new ShopSettingsDto.Choice(template.id(), template.name())).toList());
        }
        List<ShopSettingsDto.Choice> fonts = Arrays.stream(ShopFont.values())
                .map(font -> new ShopSettingsDto.Choice(font.id, font.family)).toList();
        List<ShopSettingsDto.Choice> forms = List.of(new ShopSettingsDto.Choice("klar", "Klar"),
                new ShopSettingsDto.Choice("handwerk", "Handwerk"), new ShopSettingsDto.Choice("kraeftig", "Kräftig"));
        return new ShopSettingsDto.Options(points, templates, fonts, forms);
    }

    public long revision(CompanyProfile company) {
        return ShopSettings.forCompany(company).revision;
    }

    // Applies a preset as one ordinary save (same checks and audit); the other settings stay.
    @Transactional
    public ShopSettingsDto usePreset(CompanyProfile company, ShopPermissions.Preset preset, String actor) {
        ShopSettingsDto current = get(company);
        JsonNode permissions = resolver.permissions(company).withPreset(preset).toJson();
        return save(company, new ShopSettingsDto.Update(current.reminderEnabled(), current.reminderAfterDays(),
                current.reminderRepeatDays(), current.recipients(), permissions, current.revision()), actor);
    }

    @Transactional
    public ShopSettingsDto save(CompanyProfile company, ShopSettingsDto.Update request, String actor) {
        if (request == null || request.reminderEnabled() == null || request.reminderAfterDays() == null
                || request.revision() == null) {
            throw new ApiException(400, "Die Angaben sind unvollständig. Bitte die Seite neu laden.");
        }
        if (request.reminderAfterDays() < 1 || request.reminderAfterDays() > MAX_DAYS) {
            throw new ApiException(400, "Bitte eine Frist zwischen 1 und " + MAX_DAYS + " Arbeitstagen wählen.");
        }
        Integer repeat = request.reminderRepeatDays();
        if (repeat != null && (repeat < 1 || repeat > MAX_DAYS)) {
            throw new ApiException(400, "Bitte eine Wiederholung zwischen 1 und " + MAX_DAYS + " Arbeitstagen wählen.");
        }
        List<String> recipients = recipients(request.recipients());
        ShopPermissions permissions = request.permissions() == null ? null : resolver.parse(request.permissions());
        if (permissions != null) {
            // Defaults go live in every shop at once, so they must be readable (shop-permissions spec).
            List<String> blockers = ShopDesignRules.themeBlockers(permissions.defaultTheme());
            if (!blockers.isEmpty()) {
                throw new ApiException(400, "Die vorgegebenen Farben sind kaum lesbar: " + String.join("; ", blockers)
                        + ". Bitte andere Farben wählen.");
            }
        }

        ShopSettings settings = ShopSettings.forCompany(company);
        if (settings.isPersistent()) {
            ShopSettings.getEntityManager().refresh(settings, LockModeType.PESSIMISTIC_WRITE);
        }
        if (request.revision() != settings.revision) {
            throw new ApiException(409, "Die Einstellungen wurden inzwischen geändert. Bitte neu laden.");
        }
        settings.reminderEnabled = request.reminderEnabled();
        settings.reminderAfterDays = request.reminderAfterDays();
        settings.reminderRepeatDays = repeat;
        settings.reminderRecipients = String.join("\n", recipients);
        if (permissions != null) {
            settings.permissions = permissions.toJson().toString();
        }
        settings.revision++;
        settings.updatedAt = Instant.now();
        settings.updatedBy = actor;
        if (!settings.isPersistent()) {
            settings.persist();
        }
        ShopSettingsDto saved = dto(settings, company);

        ShopSettingsChange change = new ShopSettingsChange();
        change.company = company;
        change.revision = settings.revision;
        change.changedAt = settings.updatedAt;
        change.changedBy = actor;
        try {
            ObjectNode content = objectMapper.createObjectNode();
            content.put("reminderEnabled", saved.reminderEnabled());
            content.put("reminderAfterDays", saved.reminderAfterDays());
            content.put("reminderRepeatDays", saved.reminderRepeatDays());
            content.set("recipients", objectMapper.valueToTree(saved.recipients()));
            content.set("permissions", saved.permissions());
            content.put("preset", saved.preset());
            content.put("revision", saved.revision());
            change.content = objectMapper.writeValueAsString(content);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException(exception);
        }
        change.persist();
        return saved;
    }

    // Trimmed, without duplicates (case-insensitive), at most five, each a valid address.
    static List<String> recipients(List<String> input) {
        List<String> result = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (String raw : input == null ? List.<String>of() : input) {
            String address = raw == null ? "" : raw.strip();
            if (address.isEmpty()) {
                continue;
            }
            if (!OrderEmailService.isValid(address) || address.contains("\n")) {
                throw new ApiException(400, INVALID_ADDRESS);
            }
            if (seen.add(address.toLowerCase())) {
                result.add(address);
            }
        }
        if (result.size() > MAX_RECIPIENTS) {
            throw new ApiException(400, "Bitte höchstens " + MAX_RECIPIENTS + " E-Mail-Adressen eingeben.");
        }
        return result;
    }
}
