package at.papo.partnerportal.doi;

import io.quarkus.hibernate.orm.panache.PanacheEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

// Authorization record of a customer creation (add-customer-double-opt-in D5). Plain ids instead
// of foreign keys and no customer data, so it outlives the deletion of the customer.
@Entity
@Table(name = "customer_authorization")
public class CustomerAuthorization extends PanacheEntity {

    @Column(nullable = false)
    public Long kundeId;

    @Column(nullable = false)
    public Long partnerId;

    public Long companyId;

    @Column(nullable = false, length = 255)
    public String loginSubject;

    @Column(nullable = false)
    public UUID processId;

    @Column(nullable = false)
    public Instant confirmedAt;

    @Column(nullable = false, length = 32)
    public String authorizationTextVersion;

    @Column(nullable = false, length = 32)
    public String privacyVersion;

    @Column(nullable = false, length = 32)
    public String withdrawalVersion;

    @Column(nullable = false, length = 32)
    public String termsVersion;
}
