package eu.ciechanowiec.adocent.rule.structure;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;

/**
 * Rejects a heading repeating the content and the level of an earlier heading.
 *
 * <p>Two headings of the same level and the same content give a reader two names for two different
 * places, so a table of contents and a cross-reference stop telling them apart. The first heading
 * keeps the name and every match after it receives a finding, because the first one is the one a
 * reader already learned.
 */
record DuplicateHeading() implements BuiltInCheck {

    @Override
    public RuleId id() {
        return StructureReading.rule("DuplicateHeading");
    }

    @Override
    public List<Finding> findings(Document document) {
        Map<String, String> attributes = document.reading().attributes();
        List<Heading> headings = new StructureReading(document).headings();
        List<String> named = headings.stream().map(heading -> named(heading, attributes)).toList();
        return IntStream.range(0, named.size())
            .filter(at -> named.indexOf(named.get(at)) != at)
            .mapToObj(at -> finding(headings.get(at), attributes))
            .toList();
    }

    /*
     * A heading is told from another by its level together with its content, so the same words
     * written at two different levels name two different places and repeat nothing.
     */
    private static String named(Heading heading, Map<String, String> attributes) {
        return "%d %s".formatted(heading.level(), content(heading, attributes));
    }

    private static String content(Heading heading, Map<String, String> attributes) {
        return new HeadingWording(heading.written(), attributes).normalized();
    }

    private static Finding finding(Heading heading, Map<String, String> attributes) {
        return new Finding(
            heading.line().span(heading.column(), heading.endColumn()),
            "Heading repeats the content and the level of an earlier heading: %s".formatted(
                content(heading, attributes)
            ),
            Optional.empty()
        );
    }
}
