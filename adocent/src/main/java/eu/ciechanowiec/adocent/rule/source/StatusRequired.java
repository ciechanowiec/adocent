package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.facts.BibliographyEntry;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.SourceSchemaMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.source.entry.EntrySchema;
import eu.ciechanowiec.adocent.rule.source.entry.SourceReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.stream.Stream;

/**
 * Rejects an entry whose kind always has a standing and states none.
 *
 * <p>Status bounds what a source supports. A draft contract supports a claim about what was
 * proposed, and only the concluded instrument supports a claim about what was agreed, so an entry of
 * a kind whose standing is always contestable states it rather than leaving the reader to assume the
 * stronger one. Legal acts instead state their legal effect through the type's act-standing shape.
 *
 * @param repository the project the entries are read in
 */
record StatusRequired(ProjectRepository repository) implements BuiltInCheck {

    @Override
    public RuleId id() {
        return SourceReading.rule("StatusRequired");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return new SourceReading(parsed, this.repository())
            .entries()
            .stream()
            .flatMap(entry -> finding(entry, parsed.document().language()))
            .toList();
    }

    private static Stream<Finding> finding(BibliographyEntry entry, Language language) {
        return entry.type()
            .filter(_ -> new EntrySchema(entry).statusRequired())
            .filter(_ -> entry.status().isEmpty())
            .stream()
            .map(
                type -> Finding.at(
                    entry,
                    WordingCatalog.carried().formatted(
                        SourceSchemaMessage.STATUS_REQUIRED, language, WordingCatalog.carried().text(type, language),
                        WordingCatalog.carried().text(EntrySchema.STATUS.key(), language),
                        new EntrySchema(entry).status().shape().expected(language)
                    )
                )
            );
    }
}
