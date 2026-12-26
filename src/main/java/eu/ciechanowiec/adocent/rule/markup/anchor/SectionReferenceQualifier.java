package eu.ciechanowiec.adocent.rule.markup.anchor;

import eu.ciechanowiec.adocent.document.inline.CrossReference;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.MarkupMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;

/**
 * Requires section or appendix identification beside full section titles in running prose.
 */
record SectionReferenceQualifier() implements BuiltInCheck {

    @Override
    public RuleId id() {
        return MarkupReading.rule("SectionReferenceQualifier");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        ReferenceParagraphs contexts = new ReferenceParagraphs(parsed);
        ReferenceTargets targets = new ReferenceTargets(parsed);
        SectionAnchors sections = SectionAnchors.of(parsed);
        QualifierWords words = QualifierWords.of(parsed.document().language());
        return contexts.all().stream().filter(paragraph -> !contexts.navigation(paragraph)).flatMap(
            paragraph -> new SectionReferenceText(paragraph.fragment().raw(), targets, paragraph.references(), words)
                .defects().stream().filter(reference -> !self(paragraph, reference, targets, sections)).map(
                    reference -> new Finding(
                        paragraph.span(reference),
                        WordingCatalog.carried().formatted(
                            MarkupMessage.SECTION_QUALIFIER, parsed.document().language(), reference.identifier()
                        ),
                        Optional.empty()
                    )
                )
        ).distinct().toList();
    }

    private static boolean self(
        ReferenceParagraph paragraph, CrossReference reference,
        ReferenceTargets targets, SectionAnchors sections
    ) {
        long preceding = paragraph.fragment().raw().substring(0, reference.start()).chars()
            .filter(value -> value == '\n')
            .count();
        int position = paragraph.fragment().firstLine() - 1 + Math.toIntExact(preceding);
        return targets.resolve(reference).filter(ReferenceTarget::local)
            .filter(target -> sections.naming(position).contains(target.identifier())).isPresent();
    }
}
