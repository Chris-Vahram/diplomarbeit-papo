package at.papo.partnerportal.legal;

import at.papo.partnerportal.business.LegalText;
import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;

// One immutable version of an AGB, Widerrufsbelehrung or Datenschutzerklärung
// (order-confirmation-with-legal-consent D5). The key is kind + LegalVersions.of(text), so two
// companies with the identical text share a row. Rows are only ever inserted (LegalTextArchive).
@Entity
@Table(name = "legal_text_version")
@IdClass(LegalTextVersion.Key.class)
public class LegalTextVersion extends PanacheEntityBase {

    @Id
    @Enumerated(EnumType.STRING)
    @Column(length = 16)
    public LegalText kind;

    @Id
    @Column(length = 32)
    public String version;

    @Column(nullable = false, columnDefinition = "text")
    public String text;

    @Column(name = "first_seen_at", nullable = false)
    public Instant firstSeenAt;

    public static class Key implements Serializable {
        public LegalText kind;
        public String version;

        @Override
        public boolean equals(Object other) {
            return other instanceof Key key && kind == key.kind && Objects.equals(version, key.version);
        }

        @Override
        public int hashCode() {
            return Objects.hash(kind, version);
        }
    }
}
