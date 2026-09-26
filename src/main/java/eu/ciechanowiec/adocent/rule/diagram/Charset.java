package eu.ciechanowiec.adocent.rule.diagram;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Requires ASCII characters in each recognised diagram, including its labels and arrows.
 *
 * <p>The first non-ASCII character is reported without proposing a lossy character replacement.
 */
record Charset() implements BuiltInCheck {

    private static final int ASCII_LIMIT = 128;

    private static final String MESSAGE = "The diagram contains a non-ASCII character; draw the diagram using ASCII";

    @Override
    public RuleId id() {
        return DiagramChecks.rule("Charset");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return new Diagrams(parsed).all().stream().flatMap(Charset::nonAscii).toList();
    }

    private static Stream<Finding> nonAscii(DiagramBlock block) {
        return block.lines().stream().flatMap(
            line -> IntStream.range(0, line.count()).filter(column -> line.at(column) >= ASCII_LIMIT)
                .mapToObj(column -> line.found(column, MESSAGE))
        ).limit(1);
    }
}
