package eu.ciechanowiec.adocent.convert.pdf;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.config.FootnotePlacement;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import tools.jackson.databind.JsonNode;

/**
 * Footnote typography measured from the glyph positions that the PDF actually draws.
 */
class FootnoteTypographyTest {

    private static final int LAST_NUMBER = 100;

    private static final int TWO_DIGIT_NUMBER = 10;

    private static final int LONG_REPETITIONS = 600;

    private static final int WRAPPED_REPETITIONS = 15;

    private static final double FOOTNOTE_SIZE = 8;

    private static final double RIGHT_EDGE = 547.04;

    private static final double TOLERANCE = 0.05;

    private static final String LAST_LINE_ENDING = "Finish.";

    private static final String SHORT_NOTE = "Brief.";

    private static final String EXPLANATION = "An explanation of the supporting evidence. ";

    @ParameterizedTest
    @EnumSource(FootnotePlacement.class)
    void bracketsNoteLabelsAndReferencesInProse(FootnotePlacement placement, @TempDir Path root) {
        JsonNode result = new FootnoteEvidence(root).rendered(
            "= Labels\n\nClaim.footnote:[Explanation.]\n", placement
        );
        JsonNode destinations = result.get("destinations");
        JsonNode markerPage = result.get("pages").get(destinations.get("_footnoteref_1").get("page").asInt() - 1);
        assertTrue(markerPage.get("text").asString().contains("[1]"));
        JsonNode notePage = result.get("pages").get(destinations.get("_footnotedef_1").get("page").asInt() - 1);
        JsonNode line = notePage.get("lines").valueStream()
            .filter(candidate -> candidate.get("size").asDouble() == FOOTNOTE_SIZE).findFirst().orElseThrow();
        assertEquals("[1]Explanation.", line.get("full_text").asString());
        assertEquals("Explanation.", line.get("text").asString());
    }

    @ParameterizedTest
    @CsvSource({"article,FLOATING", "book,FLOATING", "article,END", "book,END"})
    void justifiesNotesInACommonTextColumnForAllNumberWidths(
        String doctype, FootnotePlacement placement, @TempDir Path root
    ) {
        String paragraphs = IntStream.rangeClosed(1, LAST_NUMBER).mapToObj(
            number -> "Claim.footnote:[" + (List.of(1, TWO_DIGIT_NUMBER, LAST_NUMBER).contains(number)
                ? EXPLANATION.repeat(WRAPPED_REPETITIONS) + "Finish." : "Brief.") + "]\n\n"
        ).collect(Collectors.joining());
        JsonNode result = new FootnoteEvidence(root).rendered(
            "= Notes\n:doctype: " + doctype + "\n\n== Claims\n\n" + paragraphs, placement
        );
        JsonNode destinations = result.get("destinations");
        double left = destinations.get("_footnotedef_1").get("x").asDouble();
        for (int number : List.of(1, TWO_DIGIT_NUMBER, LAST_NUMBER)) {
            JsonNode definition = destinations.get("_footnotedef_" + number);
            assertEquals(left, definition.get("x").asDouble(), TOLERANCE);
            JsonNode page = result.get("pages").get(definition.get("page").asInt() - 1);
            JsonNode backlink = page.get("links").valueStream()
                .filter(link -> ("_footnoteref_" + number).equals(link.get("target").asString()))
                .findFirst().orElseThrow();
            assertTrue(backlink.get("rectangle").get(2).asDouble() < left);
        }
        assertNoteLines(result, left);
    }

    @ParameterizedTest
    @EnumSource(FootnotePlacement.class)
    void keepsTheIndentAndJustificationWhenANoteCrossesPages(FootnotePlacement placement, @TempDir Path root) {
        JsonNode result = new FootnoteEvidence(root).rendered(
            "= Continued\n\nClaim.footnote:[" + EXPLANATION.repeat(LONG_REPETITIONS) + "Finish.]\n", placement
        );
        assertTrue(result.get("pages").size() > 1);
        double left = result.get("destinations").get("_footnotedef_1").get("x").asDouble();
        assertNoteLines(result, left);
    }

    private static void assertNoteLines(JsonNode result, double left) {
        List<JsonNode> lines = result.get("pages").valueStream()
            .flatMap(page -> page.get("lines").valueStream())
            .filter(line -> line.get("size").asDouble() == FOOTNOTE_SIZE).toList();
        assertTrue(lines.size() > 1);
        lines.forEach(line -> assertNoteLine(line, left));
    }

    private static void assertNoteLine(JsonNode line, double left) {
        assertEquals(left, line.get("x").asDouble(), TOLERANCE, line.toString());
        String text = line.get("text").asString();
        if (text.endsWith(LAST_LINE_ENDING) || SHORT_NOTE.equals(text)) {
            assertTrue(line.get("right").asDouble() < RIGHT_EDGE - TOLERANCE, line.toString());
        } else {
            assertEquals(RIGHT_EDGE, line.get("right").asDouble(), TOLERANCE, line.toString());
        }
    }
}
