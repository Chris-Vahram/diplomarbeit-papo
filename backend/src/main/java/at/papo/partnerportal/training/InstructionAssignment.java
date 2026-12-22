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
import java.time.LocalDate;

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

    // Acceptance by the assigned partner (design C0). A reassignment adds a new entry, so the next
    // partner starts without one.
    public Instant acceptedAt;
    public String acceptedBy;
    public LocalDate appointmentOn;

    // The entry of the current assignment; null while nobody was assigned.
    static InstructionAssignment current(CustomerInstruction instruction) {
        return find("instruction = ?1 order by id desc", instruction).firstResult();
    }
}
