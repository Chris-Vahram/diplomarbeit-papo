package at.papo.partnerportal.doi;

import at.papo.partnerportal.customer.Kunde;
import io.quarkus.hibernate.orm.panache.PanacheEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;

// Confirmation link of a portal customer (add-customer-double-opt-in D2). Only the SHA-256 hash
// is stored; the plain token exists in the mail (and in the outbox until it is sent).
@Entity
@Table(name = "customer_doi_token")
public class CustomerDoiToken extends PanacheEntity {

    public enum Kind { INITIAL, REMINDER }

    @ManyToOne(optional = false)
    public Kunde kunde;

    @Column(nullable = false, unique = true, length = 64)
    public String tokenHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    public Kind kind;

    @Column(nullable = false)
    public Instant expiresAt;

    // Set on confirmation and when a newer link or the expiry invalidates the token.
    public Instant usedAt;

    @Column(nullable = false)
    public Instant createdAt;
}
