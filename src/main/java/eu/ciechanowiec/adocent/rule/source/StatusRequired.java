package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.api.BibliographyEntry;
import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Rejects an entry whose kind always has a standing and states none.
 *
 * <p>Status bounds what a source supports. A draft contract supports a claim about what was
 * proposed, and only the concluded instrument supports a claim about what was agreed, so an entry of
 * a kind whose standing is always contestable states which of the two it is rather than leaving the
 * reader to assume the stronger one.
 *
 * @param repository the project the entries are read in
 */
record StatusRequired(ProjectRepository repository) implements BuiltInCheck {

    private static final Set<String> STANDING = Set.of("Contract");

    @Override
    public RuleId id() {
        return SourceReading.rule("StatusRequired");
    }

    @Override
    public List<Finding> findings(Document document) {
        return new SourceReading(document, this.repository())
            .entries()
            .stream()
            .flatMap(StatusRequired::finding)
            .toList();
    }

    private static Stream<Finding> finding(BibliographyEntry entry) {
        return entry.type()
            .filter(STANDING::contains)
            .filter(_ -> entry.status().isEmpty())
            .stream()
            .map(
                type -> Finding.at(
                    entry,
                    ("The %s entry states no \"%s\" field, where its standing - draft or final - decides "
                        + "what it can support").formatted(type, EntrySchema.STATUS.key())
                )
            );
    }
}
