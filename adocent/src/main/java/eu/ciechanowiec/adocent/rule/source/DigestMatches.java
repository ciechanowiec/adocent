package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.facts.BibliographyEntry;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.SourceMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.facts.term.AccessField;
import eu.ciechanowiec.adocent.facts.term.SourceFieldName;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.source.entry.BasicFieldShape;
import eu.ciechanowiec.adocent.rule.source.entry.SourceReading;
import eu.ciechanowiec.adocent.rule.source.extraction.ArchiveState;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;

/**
 * Compares each recorded digest with the bytes of its validated archive.
 *
 * <p>Schema checks own missing or malformed fields. A well-formed digest is compared independently
 * for every entry, even when several entries name the same file. Each run reads the actual bytes.
 * Extracted text, recognition caches and Git state cannot establish byte identity.
 *
 * @param evidence what the archived sources of a document give the checks, gathered once each
 */
record DigestMatches(ProjectEvidence evidence) implements BuiltInCheck {

    private static final SourceFieldName DIGEST = AccessField.SHA_256;

    private static final int DELIMITERS = 2;

    @Override
    public RuleId id() {
        return SourceReading.rule("DigestMatches");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return this.evidence().digests(parsed);
    }

    /**
     * Hashes the archived file of every entry recording a digest, several files at once.
     *
     * @param reading the document and the project its archived files are kept in
     * @return the entries whose archived bytes differ from the recorded digest, in entry order
     */
    static List<Finding> mismatches(SourceReading reading) {
        return reading.archived().parallelStream().flatMap(entry -> mismatch(reading, entry).stream()).toList();
    }

    private static Optional<Finding> mismatch(SourceReading reading, BibliographyEntry entry) {
        return Optional.ofNullable(entry.fields().get(DIGEST))
            .filter(value -> BasicFieldShape.DIGEST.fits(value, reading.document().language()))
            .map(value -> value.substring(DELIMITERS, value.length() - DELIMITERS))
            .flatMap(
                recorded -> reading.file(entry)
                    .map(ArchiveState::required)
                    .filter(state -> !state.digest().equalsIgnoreCase(recorded))
                    .map(
                        state -> reading.found(
                            entry, DIGEST,
                            WordingCatalog.carried().formatted(
                                SourceMessage.DIGEST_MISMATCH, reading.document().language(), recorded, state.digest()
                            )
                        )
                    )
            );
    }
}
