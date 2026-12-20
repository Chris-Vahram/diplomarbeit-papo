package at.papo.partnerportal.shop;

import at.papo.partnerportal.business.CompanyProfile;
import at.papo.partnerportal.mail.ShopReviewReminderMailService;
import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Review reminders (shop-settings spec, add-shop-change-review Decision 6): hourly, but acts only
// on working days from 07:00 Europe/Vienna and at most once per day and review (lastRemindedOn),
// so a restart or a second run the same morning sends nothing twice. One mail per company and
// recipient lists all reviews due that day.
@ApplicationScoped
public class ShopReviewReminderJob {

    static final int MORNING_HOUR = 7;

    @Inject
    ShopReviewReminderMailService mailService;

    @Scheduled(every = "1h", delayed = "2m", concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    void run() {
        remind(ZonedDateTime.now(ShopReviewService.ZONE));
    }

    // Returns the number of mails queued.
    @Transactional
    public int remind(ZonedDateTime now) {
        LocalDate today = now.withZoneSameInstant(ShopReviewService.ZONE).toLocalDate();
        if (!WorkingDays.isWorkingDay(today) || now.withZoneSameInstant(ShopReviewService.ZONE).getHour() < MORNING_HOUR) {
            return 0;
        }
        Map<CompanyProfile, List<ShopReviewCycle>> byCompany = new LinkedHashMap<>();
        ShopReviewCycle.<ShopReviewCycle>find("select c from ShopReviewCycle c join fetch c.shop s join fetch s.partner p"
                        + " where c.closedAt is null and s.enabledAt is not null and s.revokedAt is null"
                        + " order by p.company.id, c.firstSubmittedAt, c.id").list()
                .forEach(cycle -> byCompany.computeIfAbsent(cycle.shop.partner.company, key -> new ArrayList<>())
                        .add(cycle));
        int queued = 0;
        for (Map.Entry<CompanyProfile, List<ShopReviewCycle>> entry : byCompany.entrySet()) {
            ShopSettings settings = ShopSettings.forCompany(entry.getKey());
            if (!settings.reminderEnabled || settings.recipients().isEmpty()) {
                continue;
            }
            List<ShopReviewCycle> due = entry.getValue().stream().filter(cycle -> isDue(cycle, settings, today)).toList();
            if (due.isEmpty()) {
                continue;
            }
            List<ShopReviewReminderMailService.Line> lines = due.stream()
                    .map(cycle -> new ShopReviewReminderMailService.Line(cycle.shop.partner.displayName(),
                            ShopReviewService.isFull(cycle), ShopReviewService.waiting(cycle, today)))
                    .toList();
            for (String recipient : settings.recipients()) {
                mailService.queue(entry.getKey(), recipient, lines);
                queued++;
            }
            // Only this column and only while still open: an approval, rejection or replacement
            // committed meanwhile must not be overwritten with the state loaded above.
            ShopReviewCycle.update("lastRemindedOn = ?1 where id in ?2 and closedAt is null", today,
                    due.stream().map(cycle -> cycle.id).toList());
        }
        return queued;
    }

    // Due from the N-th working day after the first submission (replacing does not reset it);
    // again every M working days after the last reminder if repetition is set.
    static boolean isDue(ShopReviewCycle cycle, ShopSettings settings, LocalDate today) {
        if (today.equals(cycle.lastRemindedOn)) {
            return false;
        }
        LocalDate first = LocalDate.ofInstant(cycle.firstSubmittedAt, ShopReviewService.ZONE);
        if (today.isBefore(WorkingDays.plus(first, settings.reminderAfterDays))) {
            return false;
        }
        if (cycle.lastRemindedOn == null) {
            return true;
        }
        return settings.reminderRepeatDays != null
                && !today.isBefore(WorkingDays.plus(cycle.lastRemindedOn, settings.reminderRepeatDays));
    }
}
