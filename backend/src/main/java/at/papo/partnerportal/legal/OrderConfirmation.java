package at.papo.partnerportal.legal;

import io.quarkus.hibernate.orm.panache.PanacheEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.time.Instant;

// Confirmation record of a portal order (order-confirmation-with-legal-consent D3). Plain ids
// instead of foreign keys and no end-customer data, as for CustomerAuthorization. Written in the
// order transaction; only accepted orders have one, so the three ticks are always true.
@Entity
@Table(name = "order_confirmation")
public class OrderConfirmation extends PanacheEntity {

    public enum ActorRole { PARTNER, COMPANY }

    @Column(nullable = false, unique = true)
    public Long orderId;

    @Column(nullable = false)
    public Long partnerId;

    @Column(nullable = false)
    public Long kundeId;

    public Long companyId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    public ActorRole actorRole;

    @Column(nullable = false, length = 255)
    public String loginSubject;

    // preferred_username of the token, only for display; the subject is the binding identity.
    @Column(length = 255)
    public String loginName;

    @Column(nullable = false)
    public Instant confirmedAt;

    @Column(nullable = false)
    public boolean foreignAddressConfirmed;

    @Column(nullable = false)
    public boolean withdrawalConfirmed;

    @Column(nullable = false)
    public boolean termsConfirmed;

    @Column(nullable = false, length = 32)
    public String noticeTextVersion;

    @Column(nullable = false, length = 32)
    public String termsVersion;

    @Column(nullable = false, length = 32)
    public String withdrawalVersion;
}
