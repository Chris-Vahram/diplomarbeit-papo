package at.papo.partnerportal.shop;

import at.papo.partnerportal.business.CompanyProfile;
import at.papo.partnerportal.common.ApiException;
import at.papo.partnerportal.mail.OrderEmailService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.LockModeType;
import jakarta.transaction.Transactional;

import java.time.Instant;
import java.util.ArrayList;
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

    public ShopSettingsDto get(CompanyProfile company) {
        return ShopSettingsDto.from(ShopSettings.forCompany(company));
    }

    public long revision(CompanyProfile company) {
        return ShopSettings.forCompany(company).revision;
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
        settings.revision++;
        settings.updatedAt = Instant.now();
        settings.updatedBy = actor;
        if (!settings.isPersistent()) {
            settings.persist();
        }
        ShopSettingsDto saved = ShopSettingsDto.from(settings);

        ShopSettingsChange change = new ShopSettingsChange();
        change.company = company;
        change.revision = settings.revision;
        change.changedAt = settings.updatedAt;
        change.changedBy = actor;
        try {
            change.content = objectMapper.writeValueAsString(new ShopSettingsDto(saved.reminderEnabled(),
                    saved.reminderAfterDays(), saved.reminderRepeatDays(), saved.recipients(), saved.revision(), null, null));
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
