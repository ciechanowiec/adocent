package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Rejects a paragraph header written in title case or closed with a period.
 *
 * <p>A paragraph header is a heading in everything but notation, and every heading of the document
 * is written in sentence case and left unpunctuated. Writing this one differently makes the document
 * hold two capitalization conventions for one kind of thing, which the reader notices as noise long
 * before they work out the pattern.
 */
record ParagraphHeaderCase() implements BuiltInCheck {

    @Override
    public RuleId id() {
        return MarkupReading.rule("ParagraphHeaderCase");
    }

    @Override
    public List<Finding> findings(Document document) {
        return new MarkupReading(document).prose()
            .stream()
            .map(ParagraphHeader::new)
            .filter(header -> header.text().isPresent())
            .flatMap(ParagraphHeaderCase::on)
            .toList();
    }

    private static Stream<Finding> on(ParagraphHeader header) {
        return Stream.concat(ended(header), titled(header));
    }

    private static Stream<Finding> ended(ParagraphHeader header) {
        return Stream.of(header)
            .filter(ParagraphHeader::ended)
            .map(
                read -> new Finding(
                    read.line().at(read.periodColumn()),
                    "Paragraph header closed with a period, where every heading of the document is left "
                        + "unpunctuated",
                    Optional.empty()
                )
            );
    }

    private static Stream<Finding> titled(ParagraphHeader header) {
        return Stream.of(header)
            .filter(ParagraphHeader::titleCased)
            .map(
                read -> new Finding(
                    read.line().at(read.textColumn()),
                    "Paragraph header written in title case, where every heading of the document is "
                        + "written in sentence case",
                    Optional.empty()
                )
            );
    }
}
