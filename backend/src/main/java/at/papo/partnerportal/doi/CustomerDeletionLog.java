package at.papo.partnerportal.doi;

import at.papo.partnerportal.customer.DoiStatus;
import io.quarkus.hibernate.orm.panache.PanacheEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.time.Instant;

// Deletion log of end customers (add-customer-double-opt-in D6): ids and timestamps only, no
// names or addresses. PARTIAL = DOI_ABGELAUFEN (address/phone removed), FINAL = GELOESCHT after
// the DOI expiry, MANUAL = deleted by the partner. previousStatus is null for shop customers.
@Entity
@Table(name = "customer_deletion_log")
public class CustomerDeletionLog extends PanacheEntity {

    public enum Step { PARTIAL, FINAL, MANUAL }

    @Column(nullable = false)
    public Long kundeId;

    @Column(nullable = false)
    public Long partnerId;

    public Long companyId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    public Step step;

    @Enumerated(EnumType.STRING)
    @Column(length = 16)
    public DoiStatus previousStatus;

    @Column(nullable = false)
    public Instant deletedAt;
}
