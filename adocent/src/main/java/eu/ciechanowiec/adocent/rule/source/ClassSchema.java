package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.facts.BibliographyEntry;
import eu.ciechanowiec.adocent.facts.DocumentElement;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.SourceSchemaMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.source.entry.SourceClasses;
import eu.ciechanowiec.adocent.rule.source.entry.SourceReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Rejects an entry that states no route to its source, or two.
 *
 * <p>The class of a source is how the reader gets to the artifact, and it is the one thing an entry
 * cannot leave out: a source nothing states a route to cannot be obtained, and a source stated to be
 * both archived beside the document and merely on the web sends the reader two ways to what is
 * supposed to be one artifact.
 *
 * @param repository the project the entries are read in
 */
record ClassSchema(ProjectRepository repository) implements BuiltInCheck {

    @Override
    public RuleId id() {
        return SourceReading.rule("ClassSchema");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return new SourceReading(parsed, this.repository())
            .entries()
            .stream()
            .flatMap(entry -> finding(entry, parsed.document().language()).stream())
            .toList();
    }

    private static List<Finding> finding(BibliographyEntry entry, Language language) {
        Collection<SourceClasses> declared = SourceClasses.declaredBy(entry.fields().keySet());
        if (declared.isEmpty()) {
            return List.of(
                Finding.at(
                    entry,
                    WordingCatalog.carried()
                        .formatted(SourceSchemaMessage.NO_CLASS, language, SourceClasses.stated(language))
                )
            );
        }
        return declared.size() == 1 ? List.of() : List.of(mixed(entry, declared, language));
    }

    private static Finding mixed(DocumentElement entry, Collection<SourceClasses> declared, Language language) {
        WordingCatalog said = WordingCatalog.carried();
        String joiner = " %s ".formatted(said.text(SourceSchemaMessage.CLASS_JOINER, language));
        return Finding.at(
            entry,
            said.formatted(
                SourceSchemaMessage.MIXED_CLASSES, language,
                declared.stream().map(kind -> said.text(kind.label(), language)).sorted()
                    .collect(Collectors.joining(joiner))
            )
        );
    }
}
