package eu.ciechanowiec.adocent.rule.diagram;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.host.resource.CarriedResource;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Definite geometry violations and permitted variations inside recognised native drawings.
 */
class DiagramGeometryTest {

    private static final String BOXES
        = "+-------+     +-------+\n| input |---->| store |\n+-------+     +-------+";

    private static final String VERTICAL = "+---+\n| A |\n+---+\n  |\n  v\n+---+\n| B |\n+---+";

    private static final String SEQUENCE = "alpha  beta\n|      |\n|----->|\n|      |";

    private static final String ENDPOINT = "Arrow does not connect two named elements; "
        + "attach both ends to labelled boxes or named lifelines";

    @TempDir
    private Path root;

    @ParameterizedTest
    @ValueSource(strings = {"     ", "\t    "})
    void rejectsAnEmptyInteriorWithoutLosingDrawingIdentity(String empty) {
        assertEquals(
            List.of("Box has no label; name the element inside its outline"),
            new DiagramWorkspace(this.root).drawn(block(BOXES.replace("store", empty)), new ElementLabels())
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"$    ", "    X", "x    ", " A B "})
    void acceptsSymbolicAndOffCentreLabels(String label) {
        String drawing = block(BOXES.replace("store", label));
        assertEquals(List.of(), new DiagramWorkspace(this.root).drawn(drawing, new ElementLabels()));
        assertEquals(List.of(), new DiagramWorkspace(this.root).drawn(drawing, new ArrowEndpoints()));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void rejectsTwoHeadsInEitherAxis(boolean vertical) {
        String drawing = vertical ? VERTICAL.replace("  |\n", "  ^\n  |\n") : BOXES.replace("---->", "<--->");
        assertEquals(
            List.of("Arrow has two directions; use one head or draw separate arrows"),
            new DiagramWorkspace(this.root).drawn(block(drawing), new ArrowDirection())
        );
        assertEquals(List.of(), new DiagramWorkspace(this.root).drawn(block(drawing), new ArrowEndpoints()));
    }

    @ParameterizedTest
    @ValueSource(strings = {BOXES, VERTICAL, SEQUENCE, "alpha  beta\n|      |\n|----->|\n|<-----|\n|      |"})
    void acceptsSupportedDirectPathsAndSeparateOpposingArrows(String drawing) {
        assertEquals(List.of(), new DiagramWorkspace(this.root).drawn(block(drawing), new ArrowDirection()));
        assertEquals(List.of(), new DiagramWorkspace(this.root).drawn(block(drawing), new ArrowEndpoints()));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "+-------+\n| input |---->\n+-------+",
            "    +-------+\n--->| store |\n    +-------+",
            "+---+\n| A |\n+---+\n  |\n  v",
            "  |\n  v\n+---+\n| B |\n+---+",
            SEQUENCE + "\n|----->", SEQUENCE + "\n------>|"
        }
    )
    void rejectsAMissingSourceOrDestinationInEitherAxis(String drawing) {
        assertEquals(List.of(ENDPOINT), new DiagramWorkspace(this.root).drawn(block(drawing), new ArrowEndpoints()));
    }

    @Test
    void keepsTheMuseumFanOutWithoutTreatingItsTrunkAsAnAnonymousEndpoint() {
        String drawing = new CarriedResource(
            "/fixtures/Diagram/Charset/museum-ascii.txt"
        ).text().stripTrailing();
        assertEquals(List.of(), new DiagramWorkspace(this.root).drawn(block(drawing), new ElementLabels()));
        assertEquals(List.of(), new DiagramWorkspace(this.root).drawn(block(drawing), new ArrowEndpoints()));
        assertEquals(List.of(), new DiagramWorkspace(this.root).drawn(block(drawing), new ArrowDirection()));
    }

    @Test
    void retainsContainmentFindingOnARecognisedLabelAtItsWall() {
        assertEquals(
            List.of("Box wall is missing at its border column 23"),
            new DiagramWorkspace(this.root).drawn(block(BOXES.replace("store |", "storing|")), new BoxAlignment())
        );
    }

    @Test
    void keepsShortLifelinesInTheirEstablishedNameColumns() {
        assertEquals(
            List.of("Lifeline is not aligned with the fixed column its participant keeps"),
            new DiagramWorkspace(this.root).drawn(block(SEQUENCE + "\n|     |"), new LifelineAlignment())
        );
    }

    @Test
    void declinesSequenceOwnershipWithoutACompleteParticipantAssociation() {
        String drawing = block("alpha  beta\n|----->|\n|<-----|\n|----->|\n|");
        assertEquals(List.of(), new DiagramWorkspace(this.root).drawn(drawing, new LifelineAlignment()));
        assertEquals(List.of(), new DiagramWorkspace(this.root).drawn(drawing, new ArrowEndpoints()));
    }

    private static String block(String drawing) {
        return "= Title\n\n....\n" + drawing + "\n....\n";
    }
}
