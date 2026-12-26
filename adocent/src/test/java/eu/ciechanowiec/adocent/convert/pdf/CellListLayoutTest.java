package eu.ciechanowiec.adocent.convert.pdf;

import static eu.ciechanowiec.adocent.convert.pdf.PaintedPages.TOLERANCE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;

/**
 * An ordered list keeps its markers inside the block that holds it, and a list in a table cell is set
 * with a ragged edge.
 *
 * <p>The synthetic source holds a table inside a list item, so its cell lists are numbered in upper
 * Roman numerals. Two cells hold eight items, whose widest marker is wider than the theme's indent,
 * and two hold two items, whose markers fit it. Long items wrap within their narrow columns. A second
 * level list of eight items follows in prose, and the opening paragraph is long enough to wrap, so it
 * shows the justified body the cells must not take.
 *
 * <p>The PDF holds glyphs without the spaces between words, so each run is named here by its glyphs.
 */
class CellListLayoutTest {

    private static final Pattern MARKER = Pattern.compile("[IVX]+\\.");

    private static final List<String> ALPHA_INPUTS = List.of(
        "alphainputone", "alphainputtwo", "adeliberatelylongalpha", "alphainputfour", "alphainputfive",
        "alphainputsix", "alphainputseven", "alphainputeight"
    );

    private static final List<String> BETA_LIMITS = List.of(
        "betalimitone", "betalimittwo", "adeliberatelylongbeta", "betalimitfour", "betalimitfive",
        "betalimitsix", "betalimitseven", "betalimiteight"
    );

    private static final List<String> ALPHA_LIMITS = List.of("alphalimitone", "alphalimittwo");

    private static final List<String> BETA_INPUTS = List.of("betainputone", "betainputtwo");

    private static final List<String> PROSE_STEPS = List.of(
        "prosestepone", "prosesteptwo", "prosestepthree", "prosestepfour", "prosestepfive", "prosestepsix",
        "prosestepseven", "prosestepeight"
    );

    private static final String INPUTS = "Inputs";

    private static final String LIMITS = "Limits";

    private static final String TEXT = "text";

    private static final String LEFT = "left";

    private static final String RIGHT = "right";

    private static final String BASELINE = "baseline";

    /*
     * A widened list reserves exactly the room its widest marker takes, so that marker starts at the
     * edge of the block, moved in at most by the half point the converter adds when the first
     * character of a marker takes no spacing.
     */
    private static final double SNUG = 1;

    @Test
    void keepsListMarkersInsideTheirBlocksAndSetsCellsRagged(@TempDir Path root) {
        PaintedPages pages = PaintedPages.rendered(root, "cell-lists");
        Runs runs = new Runs(
            IntStream.range(0, pages.pages().size()).boxed().flatMap(
                page -> pages.pages().get(page).get(TEXT).valueStream().map(text -> new Run(page, text))
            ).toList()
        );
        assertCellMarkersInsideTheirColumns(runs);
        assertProseMarkersInsideTheirItem(runs);
        assertWideningOnlyAsFarAsNeeded(runs);
        assertFittingListsAtTheThemeIndent(runs);
        assertRaggedCells(pages.pages().get(0), runs);
    }

    private static void assertCellMarkersInsideTheirColumns(Runs runs) {
        assertMarkersFrom(runs, ALPHA_INPUTS, runs.edge(INPUTS));
        assertMarkersFrom(runs, BETA_LIMITS, runs.edge(LIMITS));
        assertMarkersFrom(runs, ALPHA_LIMITS, runs.edge(LIMITS));
        assertMarkersFrom(runs, BETA_INPUTS, runs.edge(INPUTS));
    }

    private static void assertProseMarkersInsideTheirItem(Runs runs) {
        assertMarkersFrom(runs, PROSE_STEPS, runs.item("Thesamplestepsfollow").left());
    }

    /*
     * Every item of a widened list starts at one edge, and its widest marker starts at the edge of the
     * room the list was widened to rather than further in.
     */
    private static void assertWideningOnlyAsFarAsNeeded(Runs runs) {
        assertAligned(runs, ALPHA_INPUTS);
        assertAligned(runs, BETA_LIMITS);
        JsonNode alpha = runs.marker(runs.item("alphainputeight"));
        JsonNode beta = runs.marker(runs.item("betalimiteight"));
        assertEquals(List.of("VIII.", "VIII."), List.of(alpha.get(TEXT).asString(), beta.get(TEXT).asString()));
        assertTrue(alpha.get(LEFT).asDouble() - runs.edge(INPUTS) < SNUG, alpha.toString());
        assertTrue(beta.get(LEFT).asDouble() - runs.edge(LIMITS) < SNUG, beta.toString());
    }

    private static void assertFittingListsAtTheThemeIndent(Runs runs) {
        double alpha = runs.item(ALPHA_LIMITS.getFirst()).left() - runs.edge(LIMITS);
        double beta = runs.item(BETA_INPUTS.getFirst()).left() - runs.edge(INPUTS);
        assertEquals(alpha, beta, TOLERANCE);
        assertTrue(alpha < runs.item(ALPHA_INPUTS.getFirst()).left() - runs.edge(INPUTS), runs.toString());
        assertTrue(alpha < runs.item(BETA_LIMITS.getFirst()).left() - runs.edge(LIMITS), runs.toString());
    }

    /*
     * Every run between the top and the bottom rule of the table is set without widened word spaces,
     * while the wrapped opening paragraph above it is, which shows the reader sees justification.
     */
    private static void assertRaggedCells(JsonNode page, Runs runs) {
        List<JsonNode> grid = page.get("strokes").valueStream()
            .filter(stroke -> Math.abs(stroke.get(LEFT).asDouble() - stroke.get(RIGHT).asDouble()) < TOLERANCE)
            .toList();
        double bottom = grid.stream().mapToDouble(stroke -> stroke.get("bottom").asDouble()).min().orElseThrow();
        double top = grid.stream().mapToDouble(stroke -> stroke.get("top").asDouble()).max().orElseThrow();
        List<JsonNode> cells = page.get(TEXT).valueStream().filter(
            run -> run.get(BASELINE).asDouble() > bottom && run.get(BASELINE).asDouble() < top
        ).toList();
        assertTrue(cells.stream().anyMatch(run -> run.get(TEXT).asString().startsWith("adeliberatelylong")));
        assertTrue(
            cells.stream().allMatch(run -> Math.abs(run.get("spacing").asDouble()) < TOLERANCE), cells.toString()
        );
        assertTrue(runs.item("Theopeningparagraph").text().get("spacing").asDouble() > 0, runs.toString());
    }

    private static void assertMarkersFrom(Runs runs, List<String> items, double edge) {
        List<JsonNode> markers = items.stream().map(runs::item).map(runs::marker).toList();
        assertEquals(items.size(), markers.stream().map(marker -> marker.get(TEXT).asString()).distinct().count());
        markers.forEach(marker -> assertTrue(marker.get(LEFT).asDouble() >= edge - TOLERANCE, edge + " " + marker));
    }

    private static void assertAligned(Runs runs, List<String> items) {
        assertEquals(1, items.stream().map(runs::item).mapToDouble(Run::left).distinct().count(), runs.toString());
    }

    /*
     * A run of glyphs and the index of the page that shows it.
     */
    private record Run(int page, JsonNode text) {

        double left() {
            return this.text().get(LEFT).asDouble();
        }
    }

    /*
     * Every run of the rendered fixture, in the order the pages show them.
     */
    private record Runs(List<Run> all) {

        /*
         * The text edge of a column: where its heading starts, since a heading cell and a body cell
         * take the same padding.
         */
        double edge(String heading) {
            return this.all().stream().filter(run -> heading.equals(run.text().get(TEXT).asString())).findFirst()
                .orElseThrow().left();
        }

        Run item(String opening) {
            return this.all().stream().filter(run -> run.text().get(TEXT).asString().startsWith(opening))
                .findFirst().orElseThrow(() -> new AssertionError(opening + " in " + this.all()));
        }

        /*
         * The marker of an item is the nearest run on the item's page and baseline that ends before
         * the item starts, so a marker of a neighbouring cell on the same row is never taken for it.
         */
        JsonNode marker(Run item) {
            double baseline = item.text().get(BASELINE).asDouble();
            JsonNode marker = this.all().stream().filter(run -> run.page() == item.page()).map(Run::text)
                .filter(run -> Math.abs(run.get(BASELINE).asDouble() - baseline) < TOLERANCE)
                .filter(run -> run.get(RIGHT).asDouble() <= item.left())
                .max(Comparator.comparingDouble(run -> run.get(RIGHT).asDouble())).orElseThrow();
            assertTrue(MARKER.matcher(marker.get(TEXT).asString()).matches(), marker.toString());
            return marker;
        }
    }
}
