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
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;

// One training event per partner and Fachbereich (add-partner-training-model D2); the training
// state is derived on read, never stored.
@Entity
@Table(name = "partner_training", indexes = @Index(name = "ix_partner_training_partner", columnList = "partner_id"))
public class PartnerTraining extends PanacheEntity {

    public enum Kind { GRUNDSCHULUNG, WIEDERHOLUNG }

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    public CompanyProfile company;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "partner_id", nullable = false)
    public Partner partner;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "specialist_area_id", nullable = false)
    public SpecialistArea specialistArea;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    public Kind kind;

    @Column(nullable = false)
    public LocalDate trainedOn;

    @Column(nullable = false)
    public Instant createdAt = Instant.now();

    @Column(nullable = false)
    public String createdBy;
}
