package eu.ciechanowiec.adocent.rule.diagram;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Objects to one diagram drawn with two sets of box-drawing characters at once.
 *
 * <p>A diagram drawn wholly out of plus signs and dashes is consistent, and so is one drawn wholly
 * out of the box-drawing characters of Unicode. What is not consistent is a diagram that uses both,
 * because the two sets are drawn at different weights and rarely meet cleanly, and because the
 * fonts that render one of them well are not always the fonts that render the other.
 *
 * <p>The mixing is one defect of one diagram rather than one of every line that takes part in it, so
 * a diagram is objected to once, at the first place the second set appears in it.
 */
record Charset() implements BuiltInCheck {

    private static final char CORNER = '+';

    private static final String ARMS = "-|";

    private static final String MESSAGE = "The diagram mixes ASCII box drawing with the "
        + "box-drawing characters of Unicode; draw it with one set throughout";

    @Override
    public RuleId id() {
        return DiagramChecks.rule("Charset");
    }

    @Override
    public List<Finding> findings(Document document) {
        return new Diagrams(document).all().stream().flatMap(Charset::mixed).toList();
    }

    private static Stream<Finding> mixed(DiagramBlock block) {
        return block.lines().stream().anyMatch(DiagramLine::boxDrawn)
            ? block.lines().stream().flatMap(Charset::drawnInAscii).limit(1)
            : Stream.empty();
    }

    /*
     * The signature of an ASCII drawing is a corner meeting one of its arms, which is what tells a
     * plus sign or a dash drawn as part of a box apart from one written as arithmetic or as a dash
     * inside a label. Only the first such place of a line is wanted, because the diagram as a whole
     * is objected to only once.
     */
    private static Stream<Finding> drawnInAscii(DiagramLine line) {
        return IntStream.range(0, line.count())
            .filter(column -> joined(line, column))
            .limit(1)
            .mapToObj(column -> line.found(column, MESSAGE));
    }

    private static boolean joined(DiagramLine line, int column) {
        boolean armAfterCorner = line.at(column) == CORNER && line.is(column + 1, ARMS);
        boolean cornerAfterArm = line.is(column, ARMS) && line.at(column + 1) == CORNER;
        return armAfterCorner || cornerAfterArm;
    }
}
