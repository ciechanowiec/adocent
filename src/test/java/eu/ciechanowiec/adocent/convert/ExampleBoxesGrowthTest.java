package eu.ciechanowiec.adocent.convert;

import eu.ciechanowiec.adocent.scaling.TimeGrowth;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/**
 * Enclosing the examples of a document takes time in proportion to the document.
 */
class ExampleBoxesGrowthTest {

    /*
     * Examples enough for the shorter document to take some tens of milliseconds to enclose.
     */
    private static final int EXAMPLES = 160;

    @Test
    void enclosesManyExamplesInLinearTime() {
        new TimeGrowth("Enclosing many titled examples", EXAMPLES).assertLinear(
            (size, round) -> {
                List<ExampleBoundary> boundaries = IntStream.range(0, size)
                    .mapToObj(
                        example -> new ExampleBoundary(
                            "adocentbox%dround%d".formatted(example, round),
                            ExampleRole.in(example % 2 == 0 ? "good-example" : "bad-example").orElseThrow(), true
                        )
                    ).toList();
                String xml = boundaries.stream().map(ExampleBoxesGrowthTest::example)
                    .collect(Collectors.joining("", "<w:document><w:body>", "</w:body></w:document>"));
                ExampleBoxes boxes = new ExampleBoxes(boundaries);
                return () -> boxes.applied(xml);
            }
        );
    }

    private static String example(ExampleBoundary boundary) {
        return paragraph("Prose written before the example " + boundary.identity() + ".")
            + paragraph("The caption of " + boundary.identity())
            + marker(boundary.opening())
            + paragraph("The first paragraph inside the example.")
            + "<w:p />"
            + paragraph("The second paragraph inside the example.")
            + marker(boundary.closing());
    }

    private static String paragraph(String text) {
        return "<w:p><w:pPr><w:pStyle w:val=\"BodyText\" /></w:pPr><w:r><w:rPr><w:b /></w:rPr><w:t>" + text
            + "</w:t></w:r></w:p>";
    }

    private static String marker(String name) {
        return "<w:p><w:pPr><w:pStyle w:val=\"BodyText\" /></w:pPr><w:bookmarkStart w:id=\"0\" w:name=\"" + name
            + "\" /><w:bookmarkEnd w:id=\"0\" /></w:p>";
    }
}
