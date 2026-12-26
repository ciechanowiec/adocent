package eu.ciechanowiec.adocent.rule.diagram.drawio;

import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Resource exhaustion is an incomplete assessment rather than a diagram error.
 */
class DrawioResourceTest {

    private static final int EXPIRED_SECONDS = 11;

    private static final int IDENTIFIER_LIMIT = 512;

    private static final int FINDING_LIMIT = 1000;

    private static final int ATTRIBUTE_LIMIT = 128;

    private static final int NAME_LIMIT = 256;

    private static final int POINT_LIMIT = 50_000;

    @ParameterizedTest
    @ValueSource(strings = {"id", "parent", "source", "target"})
    void refusesOversizedDiagnosticIdentifiersBeforeBuildingFindings(String attribute) {
        String cell = "<mxCell " + attribute + "=\"" + "a".repeat(IDENTIFIER_LIMIT + 1) + "\""
            + ("id".equals(attribute) ? "" : " id=\"cell\"") + "/>";
        assertThrows(FailedRunException.class, () -> DrawioExamples.assessed(cell));
    }

    @Test
    void boundsTheFindingCountBeforeRepeatingIdentifiersInMessages() {
        String cell = "<mxCell id=\"a\"><mxGeometry as=\"geometry\"><Array as=\"points\">"
            + "<mxPoint x=\"NaN\"/>".repeat(FINDING_LIMIT + 1) + "</Array></mxGeometry></mxCell>";
        assertThrows(FailedRunException.class, () -> DrawioExamples.assessed(cell));
    }

    @Test
    void refusesXmlAttributeAndNameLimitsOperationally() {
        String attributes = IntStream.range(0, ATTRIBUTE_LIMIT + 1).mapToObj(" attr%d=\"x\""::formatted)
            .collect(Collectors.joining());
        assertThrows(
            FailedRunException.class, () -> DrawioExamples.assessed("<mxCell id=\"a\"%s/>".formatted(attributes))
        );
        String named = "n".repeat(NAME_LIMIT + 1);
        assertThrows(FailedRunException.class, () -> DrawioExamples.assessed("<" + named + "/>"));
    }

    @Test
    void countsNamespaceDeclarationsAndTheirNamesAgainstXmlLimits() {
        String namespaces = IntStream.range(0, ATTRIBUTE_LIMIT + 1)
            .mapToObj(index -> " xmlns:n%d=\"urn:example:%d\"".formatted(index, index))
            .collect(Collectors.joining());
        assertThrows(
            FailedRunException.class, () -> DrawioExamples.assessed("<mxCell id=\"a\"%s/>".formatted(namespaces))
        );
        String declared = "<mxCell id=\"a\" xmlns:" + "n".repeat(NAME_LIMIT) + "=\"urn:example\"/>";
        assertThrows(FailedRunException.class, () -> DrawioExamples.assessed(declared));
    }

    @Test
    void refusesExcessivePointsAndPageIdentifiersOperationally() {
        String points = "<mxCell id=\"a\"><mxGeometry as=\"geometry\"><Array as=\"points\">"
            + "<mxPoint/>".repeat(POINT_LIMIT + 1) + "</Array></mxGeometry></mxCell>";
        assertThrows(FailedRunException.class, () -> DrawioExamples.assessed(points));
        String page = DrawioExamples.page(DrawioExamples.model("")).replace(
            "page-one", "p".repeat(IDENTIFIER_LIMIT + 1)
        );
        assertThrows(FailedRunException.class, () -> new DrawioModels(new DrawioBudget()).assessed(page));
    }

    @Test
    void refusesAnExpiredBudgetEvenWhenTheContainerHasNoSource() {
        DrawioBudget budget = new DrawioBudget(System.nanoTime() - Duration.ofSeconds(EXPIRED_SECONDS).toNanos());
        assertThrows(
            FailedRunException.class, () -> new DrawioAsset("svg", budget).assessed(
                "<svg/>".getBytes(StandardCharsets.UTF_8)
            )
        );
    }
}
