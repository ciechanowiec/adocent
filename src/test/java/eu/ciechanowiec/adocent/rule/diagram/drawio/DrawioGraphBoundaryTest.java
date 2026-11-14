package eu.ciechanowiec.adocent.rule.diagram.drawio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Identity normalization, independent pages, primary failures and resource boundaries.
 */
class DrawioGraphBoundaryTest {

    private static final int CELL_LIMIT = 10_000;

    private static final int PAGE_LIMIT = 100;

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    void retainsTextualWrapperMetadataWithoutTreatingItAsAnotherPagePayload(String language) {
        String metadata = "en".equals(language) ? "original &amp; unchanged" : "źródło &amp; opis";
        String model = DrawioExamples.model(
            "<object id=\"a\"><label>" + metadata + "</label><mxCell parent=\"1\"/></object>"
        );
        DrawioAssessment result = new DrawioModels(new DrawioBudget()).assessed(DrawioExamples.page(model));
        assertTrue(result.supported());
        assertEquals(List.of(), result.issues());
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    void rejectsNegativeDimensionsThatUnderflowToBinaryZero(String language) {
        DrawioAssessment result = DrawioExamples.assessed(DrawioExamples.vertex(language, "width=\"-1e-4000\""));
        assertEquals(List.of("DrawioGeometry"), result.issues().stream().map(DrawioIssue::rule).toList());
    }

    @ParameterizedTest
    @ValueSource(strings = {"<object/>", "<mxCell/>", "<object id=\"a\"><mxCell/><mxCell/></object>"})
    void leavesUnidentifiedAndAmbiguousCellsUnassessed(String cell) {
        DrawioAssessment result = DrawioExamples.assessed(cell);
        assertFalse(result.supported());
        assertEquals(List.of(), result.issues());
    }

    @Test
    void stopsHierarchyAndNumericChecksAfterMissingReferences() {
        DrawioAssessment result = DrawioExamples.assessed(
            "<mxCell id=\"a\" parent=\"absent\"><mxGeometry as=\"geometry\" x=\"NaN\"/></mxCell>"
        );
        assertEquals(List.of("DrawioReference"), result.issues().stream().map(DrawioIssue::rule).toList());
    }

    @ParameterizedTest
    @ValueSource(strings = {"duplicate", "text", "cdata"})
    void rejectsContradictoryExpandedPagePayloads(String kind) {
        String model = DrawioExamples.model("");
        String extra = switch (kind) {
            case "duplicate" -> model;
            case "text" -> "unexpected";
            case "cdata" -> "<![CDATA[unexpected]]>";
            case null, default -> throw new IllegalArgumentException(kind);
        };
        DrawioAssessment result = new DrawioModels(new DrawioBudget()).assessed(DrawioExamples.page(model + extra));
        assertEquals(List.of("DrawioParse"), result.issues().stream().map(DrawioIssue::rule).toList());
    }

    @Test
    void usesPageIndexesWhenNoPageIdWasDeclared() {
        String model = DrawioExamples.model("<mxCell id=\"a\" target=\"absent\"/>");
        String file = "<mxfile><diagram>" + model + "</diagram></mxfile>";
        DrawioAssessment result = new DrawioModels(new DrawioBudget()).assessed(file);
        assertEquals(Optional.of("1"), result.issues().getFirst().page());
    }

    @Test
    void leavesUnknownPageModelsUnassessed() {
        DrawioAssessment result = new DrawioModels(new DrawioBudget()).assessed(DrawioExamples.page("<foreign/>"));
        assertFalse(result.supported());
        assertEquals(List.of(), result.issues());
    }

    @Test
    void preservesNamespacedUserAttributesWithinTheXmlLimits() {
        DrawioAssessment result = DrawioExamples.assessed(
            "<mxCell id=\"a\" parent=\"1\" xmlns:user=\"urn:example\" user:data=\"kept\"/>"
        );
        assertTrue(result.supported());
        assertEquals(List.of(), result.issues());
    }

    @Test
    void reportsOneFindingForEachSeparateParentCycle() {
        DrawioAssessment result = DrawioExamples.assessed(
            "<mxCell id=\"a\" parent=\"a\"/><mxCell id=\"b\" parent=\"c\"/><mxCell id=\"c\" parent=\"b\"/>"
        );
        assertEquals(
            List.of("DrawioHierarchy", "DrawioHierarchy"), result.issues().stream().map(DrawioIssue::rule).toList()
        );
    }

    @Test
    void boundsPagesAndCellsWithoutReportingSourceDefects() {
        String pages = "<mxfile>" + ("<diagram>" + DrawioExamples.model("") + "</diagram>").repeat(PAGE_LIMIT + 1)
            + "</mxfile>";
        assertThrows(FailedRunException.class, () -> new DrawioModels(new DrawioBudget()).assessed(pages));
        String cells = IntStream.range(0, CELL_LIMIT).mapToObj(index -> "<mxCell id=\"cell-" + index + "\"/>")
            .collect(Collectors.joining());
        assertThrows(FailedRunException.class, () -> DrawioExamples.assessed(cells));
    }

    @Test
    void countsUtf8BytesWhenEnforcingTheXmlLayerLimit() {
        String text = "<svg>" + "ż".repeat(DrawioBudget.TEXT_BYTES / 2) + "</svg>";
        assertThrows(
            FailedRunException.class, () -> new DrawioAsset("svg", new DrawioBudget())
                .assessed(text.getBytes(StandardCharsets.UTF_8))
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"<mxGraphModel/>", "<mxGraphModel><root/><root/></mxGraphModel>"})
    void reportsMalformedGraphRoots(String xml) {
        DrawioAssessment result = new DrawioModels(new DrawioBudget()).assessed(xml);
        assertEquals(List.of("DrawioParse"), result.issues().stream().map(DrawioIssue::rule).toList());
    }
}
