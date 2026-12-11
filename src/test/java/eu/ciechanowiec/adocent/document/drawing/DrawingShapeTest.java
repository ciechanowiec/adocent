package eu.ciechanowiec.adocent.document.drawing;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.resource.CarriedResource;
import java.util.Optional;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Labelled connectors and damaged outlines retain drawing identity without absorbing surrounding code.
 */
class DrawingShapeTest {

    private static final String DRAWING = new CarriedResource(
        "/fixtures/Diagram/BoxAlignment/labelled-flow.txt"
    ).text().stripTrailing();

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void recognisesLabelledConnectorsDespiteAShiftedClosingBorder(boolean shifted) {
        String drawing = shifted ? DRAWING.replace(
            "                                 +-------------+", "                                +-------------+"
        ) : DRAWING;
        assertTrue(new DrawingShape(drawing.lines().toList(), Optional.empty()).recognised());
    }

    @ParameterizedTest
    @ValueSource(strings = {"print(drawing)", "= Overview", "Unrelated wording", "result = 1"})
    void declinesUnrelatedContentOutsideTheDrawing(String extra) {
        assertFalse(new DrawingShape((DRAWING + "\n" + extra).lines().toList(), Optional.empty()).recognised());
    }
}
