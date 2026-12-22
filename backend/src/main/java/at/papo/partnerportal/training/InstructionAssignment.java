package at.papo.partnerportal.training;

import at.papo.partnerportal.partner.Partner;
import io.quarkus.hibernate.orm.panache.PanacheEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "instruction_assignment")
public class InstructionAssignment extends PanacheEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "instruction_id", nullable = false, updatable = false)
    public CustomerInstruction instruction;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "partner_id", nullable = false, updatable = false)
    public Partner partner;

    @Column(nullable = false, updatable = false)
    public Instant assignedAt = Instant.now();

    @Column(nullable = false, updatable = false)
    public String assignedBy;

    // Optional reason of a manual assignment by the company; null for automatic ones.
    @Column(updatable = false, length = 500)
    public String reason;
}
