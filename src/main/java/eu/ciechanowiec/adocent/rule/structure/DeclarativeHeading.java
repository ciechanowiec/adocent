package eu.ciechanowiec.adocent.rule.structure;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Rejects a heading ending in a question mark.
 *
 * <p>A heading states the topic of its section outright, as a noun phrase or a declarative sentence.
 * A question withholds the very information the heading exists to give and reads as a teaser in a
 * table of contents, so the material the question gestures at belongs in the body instead.
 */
record DeclarativeHeading() implements BuiltInCheck {

    private static final Pattern ASKED = Pattern.compile("(\\?)\\s*$");

    @Override
    public RuleId id() {
        return StructureReading.rule("DeclarativeHeading");
    }

    @Override
    public List<Finding> findings(Document document) {
        return new StructureReading(document).headings().stream()
            .map(DeclarativeHeading::finding)
            .flatMap(Optional::stream)
            .toList();
    }

    private static Optional<Finding> finding(Heading heading) {
        Matcher asked = ASKED.matcher(heading.wording());
        return Stream.of(asked)
            .filter(Matcher::find)
            .map(found -> at(heading, found.start(1)))
            .findFirst();
    }

    private static Finding at(Heading heading, int offset) {
        int column = heading.column() + offset;
        return new Finding(
            heading.line().span(column, column),
            "Heading asks a question, where a heading states the topic of its section outright",
            Optional.empty()
        );
    }
}
