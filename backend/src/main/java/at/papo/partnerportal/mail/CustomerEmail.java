package at.papo.partnerportal.mail;

import at.papo.partnerportal.customer.Kunde;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;

// Outbox row of the DOI mails (add-customer-double-opt-in D4), written in the same transaction as
// the DOI change. The text is rendered when sending, so the plain confirmation token waits in
// linkToken until the row is finished and is cleared then (like the address masking).
@Entity
@Table(name = "customer_email")
public class CustomerEmail extends OutboxEmail {

    public enum Type { DOI_REQUEST, DOI_REMINDER, PARTNER_CUSTOMER_RECORDED, PARTNER_CUSTOMER_CONFIRMED }

    public enum RecipientRole { CUSTOMER, PARTNER }

    @ManyToOne
    public Kunde kunde;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    public Type type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    public RecipientRole recipientRole;

    // Plain confirmation token, only for DOI_REQUEST/DOI_REMINDER and only until the row is finished.
    @Column(length = 64)
    public String linkToken;

    // Deadline named in the mail (end of the link's validity).
    public Instant linkExpiresAt;

    @Override
    public String typeName() {
        return type.name();
    }

    @Override
    protected void clearSendData() {
        linkToken = null;
    }
}
