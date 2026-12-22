package at.papo.partnerportal.training;

import at.papo.partnerportal.common.ApiException;
import at.papo.partnerportal.partner.PartnerTradeProofDownload;
import io.quarkus.hibernate.orm.panache.PanacheEntity;
import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

// Proof of a confirmed instruction (design C0): online form or uploaded paper form. Written once with
// the confirmation and never changed. The person comes from a personal login or is typed; neither
// proves who was on site (P4).
@Entity
@Table(name = "instruction_proof")
public class InstructionProof extends PanacheEntity {

    public enum Type { ONLINE, PAPER }

    // filename is null for the online form.
    public record Dto(Type type, String performedBy, LocalDate performedOn, String note, String filename,
            boolean personalLogin) {
    }

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "instruction_id", nullable = false, unique = true, updatable = false)
    public CustomerInstruction instruction;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 16)
    public Type type;

    @Column(nullable = false, updatable = false, length = 120)
    public String performedBy;

    @Column(nullable = false, updatable = false)
    public LocalDate performedOn;

    @Column(updatable = false, length = 1000)
    public String note;

    @Column(nullable = false, updatable = false)
    public String confirmedByLogin;

    // Confirmed with a personal login, whose name is performedBy; null (before
    // add-personal-partner-logins) and false = typed name. The subject stays on the server.
    @Column(name = "personal_login", updatable = false)
    public Boolean personalLogin;

    @Column(name = "confirmed_by_subject", updatable = false)
    public String confirmedBySubject;

    @Column(nullable = false, updatable = false)
    public Instant createdAt = Instant.now();

    @Basic(fetch = FetchType.LAZY)
    @Column(updatable = false)
    public byte[] data;

    @Column(updatable = false, length = 32)
    public String contentType;

    @Column(updatable = false)
    public String filename;

    // Projection: the file itself is only read for a download.
    static Dto dto(CustomerInstruction instruction) {
        return getEntityManager().createQuery("""
                select new at.papo.partnerportal.training.InstructionProof$Dto(
                    p.type, p.performedBy, p.performedOn, p.note, p.filename,
                    coalesce(p.personalLogin, false))
                from InstructionProof p where p.instruction = :instruction
                """, Dto.class).setParameter("instruction", instruction).getResultStream().findFirst().orElse(null);
    }

    record Confirmer(boolean personalLogin, String subject, String name) {
    }

    // Who confirmed the case, without loading the case or the file; null if not confirmed.
    static Confirmer confirmer(Long instructionId) {
        return getEntityManager().createQuery("""
                select new at.papo.partnerportal.training.InstructionProof$Confirmer(
                    coalesce(p.personalLogin, false), p.confirmedBySubject, p.performedBy)
                from InstructionProof p where p.instruction.id = :id
                """, Confirmer.class).setParameter("id", instructionId).getResultStream().findFirst().orElse(null);
    }

    // Day of the instruction per case id, without loading the files.
    static Map<Long, LocalDate> performedOn(List<CustomerInstruction> cases) {
        return cases.isEmpty() ? Map.of() : getEntityManager().createQuery(
                "select p.instruction.id, p.performedOn from InstructionProof p where p.instruction in :cases", Object[].class)
                .setParameter("cases", cases).getResultStream()
                .collect(Collectors.toMap(row -> (Long) row[0], row -> (LocalDate) row[1]));
    }

    // Loads the file as well; null without a proof.
    public static InstructionProof of(CustomerInstruction instruction) {
        return find("instruction", instruction).firstResult();
    }

    // The caller has already checked access to the case.
    static PartnerTradeProofDownload download(Long instructionId) {
        InstructionProof proof = find("instruction.id = ?1 and type = ?2", instructionId, Type.PAPER).firstResult();
        if (proof == null) {
            throw new ApiException(404, "Nachweis nicht gefunden.");
        }
        return new PartnerTradeProofDownload(proof.data, proof.contentType, proof.filename);
    }
}
