package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.facts.BibliographyEntry;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.Optional;

/**
 * Compares each recorded digest with the bytes of its validated archive.
 *
 * <p>Schema checks own missing or malformed fields. A well-formed digest is compared independently
 * for every entry, even when several entries name the same file. Each run reads the actual bytes.
 * Extracted text, recognition caches and Git state cannot establish byte identity.
 *
 * @param repository the project that owns the archive
 */
record DigestMatches(ProjectRepository repository) implements BuiltInCheck {

    private static final String DIGEST = "SHA-256";

    private static final int DELIMITERS = 2;

    @Override
    public RuleId id() {
        return SourceReading.rule("DigestMatches");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        SourceReading reading = new SourceReading(parsed, this.repository());
        return reading.archived().stream().flatMap(entry -> mismatch(reading, entry).stream()).toList();
    }

    private static Optional<Finding> mismatch(SourceReading reading, BibliographyEntry entry) {
        return Optional.ofNullable(entry.fields().get(DIGEST))
            .filter(value -> FieldShape.DIGEST.fits(value, reading.document().language()))
            .map(value -> value.substring(DELIMITERS, value.length() - DELIMITERS))
            .flatMap(
                recorded -> reading.file(entry)
                    .map(ArchiveState::required)
                    .filter(state -> !state.digest().equalsIgnoreCase(recorded))
                    .map(
                        state -> reading.found(
                            entry, DIGEST,
                            "The recorded SHA-256 %s does not match the archived bytes; their SHA-256 is %s"
                                .formatted(recorded, state.digest())
                        )
                    )
            );
    }
}
