package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.Paragraph;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.api.SourceSpan;
import eu.ciechanowiec.adocent.document.AnchorText;
import eu.ciechanowiec.adocent.document.SourceFragment;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Requires English prose to identify an inherited section title as a section.
 *
 * <p>The parsed paragraph supplies the boundary, while the retained source supplies the reference
 * and its exact position. Shared qualifiers therefore survive wrapping without leaking into the
 * next paragraph or a neighboring table cell.
 */
record SectionReferenceQualifier() implements BuiltInCheck {

    @Override
    public RuleId id() {
        return MarkupReading.rule("SectionReferenceQualifier");
    }

    @Override
    public List<Finding> findings(Document document) {
        Set<String> sections = SectionAnchors.of(new MarkupReading(document).lines()).ids();
        AnchorText titles = AnchorText.of(document);
        Set<SourceSpan> self = new SelfReference().findings(document).stream()
            .map(Finding::span).collect(Collectors.toUnmodifiableSet());
        return document.body().paragraphs().stream()
            .flatMap(SectionReferenceQualifier::within)
            .distinct()
            .flatMap(paragraph -> fragment(document, paragraph.span()).stream())
            .flatMap(fragment -> inFragment(fragment, titles, sections))
            .filter(finding -> !self.contains(finding.span()))
            .distinct()
            .toList();
    }

    private static Stream<Paragraph> within(Paragraph paragraph) {
        return Stream.concat(
            Stream.of(paragraph), paragraph.continuations().stream()
                .flatMap(SectionReferenceQualifier::within)
        );
    }

    private static Optional<SourceFragment> fragment(Document document, SourceSpan span) {
        return IntStream.range(0, document.source().count())
            .filter(index -> document.source().at(index + 1).path().equals(span.path()))
            .filter(index -> document.source().at(index + 1).number() == span.startLine())
            .findFirst().stream()
            .mapToObj(
                index -> new SourceFragment(
                    document.source(), index + 1, span.startColumn(),
                    span.endLine() - span.startLine() + 1, span.endColumn()
                )
            )
            .findFirst();
    }

    private static Stream<Finding> inFragment(SourceFragment fragment, AnchorText titles, Set<String> sections) {
        return new SectionReferenceText(fragment.raw(), titles, sections).defects().stream()
            .map(
                reference -> new Finding(
                    fragment.spanOf(reference.start(), reference.start() + 1),
                    "Section reference '%s' needs a qualifier on one side only, such as 'the section', "
                        .formatted(reference.group(1))
                        + "or concise explicit link text",
                    Optional.empty()
                )
            );
    }
}
