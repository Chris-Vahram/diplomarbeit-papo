package at.papo.partnerportal.mail;

import at.papo.partnerportal.business.CompanyProfile;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

// Outbox row of a review reminder (shop-settings spec "Reminder deadline and sending"): one mail
// per recipient address of the company listing all reviews due that morning. The lines are
// stored ready to render and cleared once the row is finished.
@Entity
@Table(name = "shop_review_reminder_email")
public class ShopReviewReminderEmail extends OutboxEmail {

    @ManyToOne(optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    public CompanyProfile company;

    // One review per line: partner name, tab, "Vollprüfung"/"Änderung", tab, working days waiting.
    @Column(columnDefinition = "text")
    public String lines;

    @Override
    public String typeName() {
        return "SHOP_REVIEW_REMINDER";
    }

    @Override
    protected void clearSendData() {
        lines = null;
    }
}
