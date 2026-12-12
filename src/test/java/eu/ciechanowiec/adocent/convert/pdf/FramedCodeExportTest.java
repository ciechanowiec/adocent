package eu.ciechanowiec.adocent.convert.pdf;

import static eu.ciechanowiec.adocent.convert.pdf.PaintedPages.enclosing;
import static eu.ciechanowiec.adocent.convert.pdf.PaintedPages.text;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.docx.ConversionFixture;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;

/**
 * An inline code frame stays one frame around its span and stays inside the cell that holds it.
 *
 * <p>The synthetic source holds a bare address the converter breaks for wrapping, a path that fills
 * the first column of a table set in from the margin, both with and without a link, a short path in
 * the same column, and a long address that wraps across the lines of a narrow cell.
 */
class FramedCodeExportTest {

    private static final String ADDRESS = "https://example.invalid/photo.png?flag";

    private static final String WRAPPED = "https://example.invalid/first/second/third/fourth";

    private static final String FILLING = "/abcdefghij/";

    private static final String SHORT = "/abc/";

    private static final double OFFSET = 1;

    private static final double THIN_FRAME = 0.5;

    private static final double LINK_FRAME = 1;

    private static final double CLEARANCE = 1;

    private static final double SLIVER = 2.5;

    private static final double MINIMUM_HEIGHT = 10;

    private static final List<Integer> GRID = List.of(226, 230, 236);

    @Test
    void keepsEachInlineCodeFrameWholeAndInsideItsCell(@TempDir Path root) {
        PaintedPages pages = PaintedPages.rendered(root, "framed-code");
        assertOneFrameAroundABreakableAddress(pages);
        assertNoSliverAroundABreakOpportunity(pages);
        assertOneFramePerLineOfAWrappedAddress(pages);
        assertFillingFramesClearOfTheRule(pages);
        assertAirBetweenAShortPathAndItsFrame(pages);
    }

    /*
     * The two tables of the list item stand next to each other, so the writer puts an empty paragraph
     * between them, and the formatting reads that paragraph without losing track of the cells around it.
     */
    @Test
    void exportsBothTablesOfTheListItemToDocx(@TempDir Path root) {
        String document = new ConversionFixture(root, "framed-code").formatted().text("word/document.xml");
        assertEquals(2, document.split("<w:tbl>", -1).length - 1, document);
        assertTrue(document.contains("<w:p />"), document);
        assertTrue(document.contains(WRAPPED), document);
        assertTrue(document.contains("All internal fixture links resolve here."), document);
    }

    private static void assertOneFrameAroundABreakableAddress(PaintedPages pages) {
        JsonNode page = pages.page(ADDRESS);
        JsonNode address = text(page, ADDRESS);
        assertEquals(1, frames(page).stream().filter(frame -> enclosing(frame, address)).count(), page.toString());
    }

    private static void assertNoSliverAroundABreakOpportunity(PaintedPages pages) {
        pages.pages().valueStream().forEach(
            page -> assertFalse(frames(page).stream().anyMatch(frame -> width(frame) <= SLIVER), page.toString())
        );
    }

    private static void assertOneFramePerLineOfAWrappedAddress(PaintedPages pages) {
        JsonNode page = pages.pages().valueStream()
            .filter(value -> pieces(value).size() > 1).findFirst().orElseThrow();
        List<JsonNode> pieces = pieces(page);
        assertEquals(
            WRAPPED, pieces.stream().map(piece -> piece.get("text").asString()).collect(Collectors.joining())
        );
        for (JsonNode piece : pieces) {
            assertEquals(1, frames(page).stream().filter(frame -> enclosing(frame, piece)).count(), piece.toString());
        }
    }

    private static void assertFillingFramesClearOfTheRule(PaintedPages pages) {
        JsonNode page = pages.page(SHORT);
        List<JsonNode> filling = page.get("text").valueStream()
            .filter(run -> run.get("text").asString().startsWith(FILLING)).toList();
        List<Double> widths = filling.stream().map(run -> enclosed(page, run))
            .map(frame -> frame.get("width").asDouble()).distinct().sorted().toList();
        assertEquals(List.of(THIN_FRAME, LINK_FRAME), widths, page.toString());
        for (JsonNode run : filling) {
            JsonNode frame = enclosed(page, run);
            double edge = frame.get("right").asDouble() + frame.get("width").asDouble() / 2;
            double rule = rules(page, frame).stream().filter(value -> value > frame.get("left").asDouble())
                .min(Comparator.naturalOrder()).orElseThrow();
            assertTrue(rule - edge >= CLEARANCE, "frame edge " + edge + " against rule " + rule);
        }
    }

    private static void assertAirBetweenAShortPathAndItsFrame(PaintedPages pages) {
        JsonNode page = pages.page(SHORT);
        JsonNode path = text(page, SHORT);
        JsonNode frame = enclosed(page, path);
        double glyphs = path.get("right").asDouble() - path.get("left").asDouble();
        assertEquals(glyphs + 2 * OFFSET, width(frame), PaintedPages.TOLERANCE * 2, frame.toString());
    }

    private static List<JsonNode> frames(JsonNode page) {
        return page.get("strokes").valueStream().filter(
            stroke -> stroke.get("top").asDouble() - stroke.get("bottom").asDouble() > MINIMUM_HEIGHT
                && width(stroke) > 0
        ).toList();
    }

    private static JsonNode enclosed(JsonNode page, JsonNode run) {
        return frames(page).stream().filter(frame -> enclosing(frame, run)).findFirst().orElseThrow();
    }

    private static List<JsonNode> pieces(JsonNode page) {
        return page.get("text").valueStream().filter(
            run -> run.get("text").asString().length() > 2 && WRAPPED.contains(run.get("text").asString())
        ).sorted(Comparator.comparingDouble(run -> -run.get("baseline").asDouble())).toList();
    }

    private static List<Double> rules(JsonNode page, JsonNode frame) {
        return page.get("strokes").valueStream().filter(stroke -> gridline(stroke) && beside(stroke, frame))
            .map(stroke -> stroke.get("left").asDouble()).toList();
    }

    private static boolean gridline(JsonNode stroke) {
        return width(stroke) == 0 && GRID.equals(stroke.get("color").valueStream().map(JsonNode::asInt).toList());
    }

    private static boolean beside(JsonNode stroke, JsonNode frame) {
        return stroke.get("bottom").asDouble() <= frame.get("bottom").asDouble()
            && stroke.get("top").asDouble() >= frame.get("top").asDouble();
    }

    private static double width(JsonNode stroke) {
        return stroke.get("right").asDouble() - stroke.get("left").asDouble();
    }
}
