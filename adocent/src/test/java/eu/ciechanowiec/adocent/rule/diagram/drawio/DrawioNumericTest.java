package eu.ciechanowiec.adocent.rule.diagram.drawio;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Numeric syntax and field semantics in equally deep English and Polish scenarios.
 */
class DrawioNumericTest {

    @ParameterizedTest
    @MethodSource("invalid")
    void refusesNonfiniteAndMalformedCoordinates(String language, String value) {
        DrawioAssessment result = DrawioExamples.assessed(DrawioExamples.vertex(language, "x=\"" + value + "\""));
        assertEquals(List.of("DrawioGeometry"), result.issues().stream().map(DrawioIssue::rule).toList());
    }

    @ParameterizedTest
    @MethodSource("valid")
    void acceptsFiniteNegativePositionsOmittedDefaultsAndZeroDimensions(String language, String geometry) {
        DrawioAssessment result = DrawioExamples.assessed(DrawioExamples.vertex(language, geometry));
        assertEquals(List.of(), result.issues());
    }

    @ParameterizedTest
    @MethodSource("unconstrained")
    void preservesRelativeGeometryOffsetsAndUnsupportedShapeDimensionSemantics(String language, String fragment) {
        String vertex = DrawioExamples.vertex(language, "width=\"-20\"");
        String changed = "relative".equals(fragment) ? vertex.replace("width=", "relative=\"1\" width=")
            : styled(vertex, fragment);
        assertEquals(List.of(), DrawioExamples.assessed(changed).issues());
    }

    @ParameterizedTest
    @MethodSource("nested")
    void checksOnlyDeclaredNestedGeometryFields(String language, String nested) {
        String vertex = DrawioExamples.vertex(language, "x=\"0\"").replace(
            "/></mxCell>", ">" + nested + "</mxGeometry></mxCell>"
        );
        DrawioAssessment result = DrawioExamples.assessed(vertex);
        assertEquals(List.of("DrawioGeometry"), result.issues().stream().map(DrawioIssue::rule).toList());
    }

    private static String styled(String vertex, String fragment) {
        String replacement = "edge".equals(fragment) ? "edge=\"1\"" : "vertex=\"1\" style=\"" + fragment + "\"";
        return vertex.replace("vertex=\"1\"", replacement);
    }

    private static Stream<Arguments> invalid() {
        return pairs(List.of("NaN", "Infinity", "-Infinity", "1e999", "", "1px", "0x10", "1,5", "1.2.3", " 1", "1f"));
    }

    private static Stream<Arguments> valid() {
        return pairs(List.of("", "x=\"-20\"", "y=\"+.5e-2\"", "width=\"0\" height=\"0\"", "x=\"1.\"", "x=\"-0\""));
    }

    private static Stream<Arguments> unconstrained() {
        return pairs(List.of("relative", "edge", "shape=custom;", "ellipse;", "shape=ellipse;", "custom;"));
    }

    private static Stream<Arguments> nested() {
        return pairs(
            List.of(
                "<mxPoint as=\"sourcePoint\" x=\"NaN\"/>", "<mxPoint as=\"targetPoint\" y=\"1e999\"/>",
                "<mxPoint as=\"offset\" x=\"oops\"/>", "<Array as=\"points\"><mxPoint x=\"Infinity\"/></Array>",
                "<mxRectangle as=\"alternateBounds\" width=\"NaN\"/>"
            )
        );
    }

    private static Stream<Arguments> pairs(List<String> values) {
        return Stream.of("en", "pl").flatMap(language -> values.stream().map(value -> Arguments.of(language, value)));
    }
}
