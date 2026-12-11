package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.facts.BibliographyEntry;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.SourceMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.source.entry.SourceReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;

/**
 * Rejects an entry naming an archived file the project does not hold.
 *
 * <p>An entry of the archived file class promises the reader a copy kept beside the document, and
 * that copy is the whole point of the class: the reader opens it rather than trusting the entry. A
 * path leading to no file leaves every claim citing the entry with nothing behind it, which is worse
 * than citing a source that was never archived, because the entry says the copy is there.
 *
 * <p>A path is resolved through the project rather than followed, so a path climbing out of the
 * archive subtree or passing through any symbolic link reaches no file, exactly as a path
 * pointing at nothing does. An absolute path is refused even when it names a file in the archive.
 *
 * @param repository the project the archived sources are kept in
 */
record FileExists(ProjectRepository repository) implements BuiltInCheck {

    @Override
    public RuleId id() {
        return SourceReading.rule("FileExists");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        SourceReading reading = new SourceReading(parsed, this.repository());
        return reading.archived().stream().flatMap(entry -> missing(reading, entry).stream()).toList();
    }

    private static Optional<Finding> missing(SourceReading reading, BibliographyEntry entry) {
        return reading.file(entry).isPresent()
            ? Optional.empty()
            : reading.named(entry)
                .map(
                    path -> reading.found(
                        entry, SourceReading.ARCHIVE,
                        WordingCatalog.carried().formatted(
                            SourceMessage.PATH_OUTSIDE, reading.document().language(), path
                        )
                    )
                );
    }
}
