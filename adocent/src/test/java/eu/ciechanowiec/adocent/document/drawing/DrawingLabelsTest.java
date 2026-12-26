package eu.ciechanowiec.adocent.document.drawing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Connector wording has a finite placement and cannot become arrow geometry.
 */
class DrawingLabelsTest {

    private static final int HORIZONTAL_END = 15;

    private static final String VERTICAL
        = "   +-----+\n   | Elm |\n   +-----+\n      |\n      v\n   +-----+\n   | Oak |\n   +-----+";

    private static final String HORIZONTAL
        = "+-----+         +-----+\n| Elm |-------->| Oak |\n+-----+         +-----+";

    @Test
    void keepsAnIsolatedVerticalArrowheadBesideAHorizontalShaft() {
        List<String> lines = HORIZONTAL.replaceFirst(" {9}", "   v     ").lines().toList();
        assertEquals(
            List.of(
                new DrawingArrow(new DrawingPoint(1, 7), new DrawingPoint(1, HORIZONTAL_END), true),
                new DrawingArrow(new DrawingPoint(0, 10), new DrawingPoint(0, 10), false)
            ), DrawingArrow.in(lines)
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"      | Archive", "Save  |", "      | Archive/trail", "      | Oak-vault"})
    void keepsVerticalAnnotationsOutOfArrowGeometry(String labelled) {
        List<String> lines = VERTICAL.replace("      |\n", labelled + "\n").lines().toList();
        assertTrue(new DrawingShape(lines, Optional.empty()).recognised());
        assertEquals(
            List.of(new DrawingArrow(new DrawingPoint(3, 6), new DrawingPoint(4, 6), false)),
            DrawingArrow.in(lines)
        );
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 2})
    void keepsHorizontalAnnotationsWithinTheShaftColumns(int row) {
        List<String> lines = HORIZONTAL.lines().toList();
        List<String> labelled = IntStream.range(0, lines.size()).mapToObj(
            index -> index == row ? lines.get(index).replace("         ", " Archive ") : lines.get(index)
        ).toList();
        assertTrue(new DrawingShape(labelled, Optional.empty()).recognised());
        assertEquals(
            List.of(new DrawingArrow(new DrawingPoint(1, 7), new DrawingPoint(1, HORIZONTAL_END), true)),
            DrawingArrow.in(labelled)
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"      | x = 1", "      | x=1", "      | print(x)", "      | `quoted`", "      | foo.bar"})
    void rejectsUnsupportedAnnotationSyntax(String labelled) {
        assertFalse(
            new DrawingShape(VERTICAL.replace("      |\n", labelled + "\n").lines().toList(), Optional.empty())
                .recognised()
        );
    }
}
