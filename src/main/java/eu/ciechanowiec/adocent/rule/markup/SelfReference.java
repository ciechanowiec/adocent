package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Rejects a cross-reference to the heading of the section the reference stands in.
 *
 * <p>A reader following such a link arrives where they already were. The link therefore navigates
 * nowhere while promising a destination, and the section's own name is written as plain text instead.
 * A reference to a concept defined inside the same section is a different thing and stays: it points
 * at a definition rather than at the section the reader is reading.
 */
record SelfReference() implements BuiltInCheck {

    @Override
    public RuleId id() {
        return MarkupReading.rule("SelfReference");
    }

    @Override
    public List<Finding> findings(Document document) {
        List<MarkupLine> lines = new MarkupReading(document).lines();
        SectionAnchors sections = new SectionAnchors(lines);
        return IntStream.range(0, lines.size())
            .boxed()
            .flatMap(position -> own(sections, lines.get(position), position))
            .map(SelfReference::finding)
            .toList();
    }

    private static Stream<ReferenceMark> own(
        SectionAnchors sections, MarkupLine line, int position
    ) {
        return Optional.of(line)
            .filter(MarkupLine::prose)
            .map(prose -> referring(sections.naming(position), prose))
            .orElseGet(Stream::empty);
    }

    private static Stream<ReferenceMark> referring(Collection<String> naming, MarkupLine line) {
        return MarkupReferences.on(line).filter(reference -> naming.contains(reference.target()));
    }

    private static Finding finding(ReferenceMark reference) {
        return new Finding(
            reference.span(),
            "Cross-reference to '%s' targets the heading of the section the reference stands in, "
                .formatted(reference.target())
                + "so it navigates nowhere",
            Optional.empty()
        );
    }
}
