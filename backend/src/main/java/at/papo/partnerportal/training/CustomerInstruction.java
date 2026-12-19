package at.papo.partnerportal.training;

import at.papo.partnerportal.business.CompanyProfile;
import at.papo.partnerportal.category.SpecialistArea;
import at.papo.partnerportal.partner.Partner;
import io.quarkus.hibernate.orm.panache.PanacheEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;

import java.time.Instant;

@Entity
@Table(name = "customer_instruction", uniqueConstraints = @UniqueConstraint(
        name = "uk_instruction_position", columnNames = {"company_id", "order_reference", "position_reference"}))
public class CustomerInstruction extends PanacheEntity {

    public enum Status { ZUTEILUNG_ERFORDERLICH, ZUGETEILT, NACHWEIS_VORHANDEN }

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    public CompanyProfile company;

    @Column(name = "order_reference", nullable = false, updatable = false)
    public Long orderReference;

    @Column(name = "position_reference", nullable = false, updatable = false)
    public Long positionReference;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "seller_id", nullable = false, updatable = false)
    public Partner seller;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "specialist_area_id", nullable = false, updatable = false)
    public SpecialistArea specialistArea;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_partner_id")
    public Partner assignedPartner;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    public Status status;

    public Instant confirmedAt;
    public String confirmedBy;
    public String proofReference;
    public Long confirmedFromRevision;

    @Version
    public long revision;

    @Column(nullable = false, updatable = false)
    public Instant createdAt = Instant.now();
}
