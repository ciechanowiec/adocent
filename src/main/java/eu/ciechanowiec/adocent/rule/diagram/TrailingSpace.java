package eu.ciechanowiec.adocent.rule.diagram;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.stream.Stream;

/**
 * Objects to whitespace at the end of a line of a diagram.
 *
 * <p>Whitespace at the end of a line draws nothing, so it cannot be seen in the drawing and cannot
 * be seen in the sources either. What it does instead is make the line longer than it looks, which
 * is how a diagram comes to be edited into misalignment by an author who lined up what was visible.
 */
record TrailingSpace() implements BuiltInCheck {

    private static final String MESSAGE
        = "The line of the diagram ends in whitespace that draws nothing; remove it";

    @Override
    public RuleId id() {
        return DiagramChecks.rule("TrailingSpace");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return new Diagrams(parsed).all().stream()
            .flatMap(block -> block.lines().stream())
            .flatMap(TrailingSpace::trailing)
            .toList();
    }

    private static Stream<Finding> trailing(DiagramLine line) {
        int drawn = line.stripped();
        return drawn == line.count() ? Stream.empty() : Stream.of(line.found(drawn, MESSAGE));
    }
}
