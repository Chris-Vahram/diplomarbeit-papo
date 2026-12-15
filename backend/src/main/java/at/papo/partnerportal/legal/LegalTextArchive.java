package at.papo.partnerportal.legal;

import at.papo.partnerportal.business.CompanyProfile;
import at.papo.partnerportal.business.LegalText;
import at.papo.partnerportal.doi.LegalVersions;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

// Insert-if-absent store of legal text versions (order-confirmation-with-legal-consent D5):
// on saving the profile, on every consent and once at startup. ON CONFLICT DO NOTHING keeps
// concurrent first sightings of the same text from failing the surrounding transaction.
@ApplicationScoped
public class LegalTextArchive {

    // The texts a consent refers to; the Impressum is never consented to.
    static final List<LegalText> VERSIONED = List.of(LegalText.AGB, LegalText.WIDERRUF, LegalText.DATENSCHUTZ);

    @Inject
    EntityManager entityManager;

    // Runs inside the caller's transaction.
    public void storeCurrent(CompanyProfile company) {
        if (company == null) {
            return;
        }
        for (LegalText kind : VERSIONED) {
            store(kind, kind.of(company));
        }
    }

    public Optional<LegalTextVersion> find(LegalText kind, String version) {
        return LegalTextVersion.find("kind = ?1 and version = ?2", kind, version).firstResultOptional();
    }

    @Transactional
    public void migrate() {
        CompanyProfile.<CompanyProfile>listAll().forEach(this::storeCurrent);
    }

    private void store(LegalText kind, String text) {
        String version = LegalVersions.of(text);
        if (LegalVersions.PLACEHOLDER.equals(version)) {
            return;
        }
        entityManager.createNativeQuery("insert into legal_text_version (kind, version, text, first_seen_at) "
                        + "values (?1, ?2, ?3, ?4) on conflict do nothing")
                .setParameter(1, kind.name())
                .setParameter(2, version)
                .setParameter(3, text)
                .setParameter(4, Instant.now())
                .executeUpdate();
    }
}
