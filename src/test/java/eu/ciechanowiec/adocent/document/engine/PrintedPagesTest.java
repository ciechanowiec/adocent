package eu.ciechanowiec.adocent.document.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.SourceLine;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/*
 * The pages a document takes once printed, estimated from its sources. What is read here is how the
 * estimate moves with what a document holds rather than the exact figure, which was calibrated
 * against converted documents and would only restate the constants.
 */
class PrintedPagesTest {

    private static final String SENTENCE = "The client asked for a report that the team wrote in a week. ";

    private static final int PARAGRAPHS = 200;

    private static final int REPEATS = 8;

    private static final int FEWEST = 17;

    private static final int MOST = 24;

    /*
     * A table of contents takes a page and a half, and a title page takes a whole one.
     */
    private static final double CONTENTS_AND_TITLE = 2.5;

    private static final double PRECISION = 0.1;

    @Test
    void givesEveryDocumentAtLeastOnePage() {
        assertEquals(1, pages(List.of("= Title")));
    }

    /*
     * Two hundred paragraphs of about five hundred characters each fill about twenty pages of
     * ten-point text, so the estimate lands in that neighbourhood rather than anywhere at all.
     */
    @Test
    void fillsAPageWithAboutAPageOfProse() {
        int estimated = pages(prose());
        assertTrue(estimated >= FEWEST && estimated <= MOST, String.valueOf(estimated));
    }

    @Test
    void addsTheTableOfContentsAndTheTitlePage() {
        List<String> body = prose();
        List<String> fronted = new ArrayList<>(List.of("= Title", ":toc:", ":title-page:", ""));
        fronted.addAll(body);
        double added = new PageLayout(fronted).pages() - new PageLayout(body).pages();
        assertEquals(CONTENTS_AND_TITLE, added, PRECISION);
    }

    /*
     * A listing takes a line of the page for every line it holds, while the same lines inside a
     * comment block are never printed.
     */
    @Test
    void countsAListingAndSkipsACommentBlock() {
        List<String> listed = fenced("----");
        List<String> commented = fenced("////");
        assertTrue(new PageLayout(listed).pages() > 2 * new PageLayout(commented).pages());
    }

    @Test
    void givesATableRowAsTheHeightOfItsTallestCell() {
        String cell = "| " + SENTENCE.repeat(REPEATS);
        double narrow = new PageLayout(List.of("[cols=\"4*\"]", "|===", cell, "| a", "| b", "| c", "|===")).pages();
        double wide = new PageLayout(List.of("[cols=\"1\"]", "|===", cell, "| a", "| b", "| c", "|===")).pages();
        assertTrue(narrow > wide, narrow + " " + wide);
    }

    private static int pages(List<String> lines) {
        Path file = Path.of("README.adoc");
        List<SourceLine> numbered = IntStream.range(0, lines.size())
            .mapToObj(index -> new SourceLine(file, index + 1, lines.get(index)))
            .toList();
        return PrintedPages.of(new DocumentSource(numbered)).count();
    }

    private static List<String> prose() {
        return IntStream.range(0, PARAGRAPHS)
            .mapToObj(_ -> List.of(SENTENCE.repeat(REPEATS).strip(), ""))
            .flatMap(List::stream)
            .toList();
    }

    private static List<String> fenced(String fence) {
        List<String> lines = new ArrayList<>(List.of(fence));
        lines.addAll(Collections.nCopies(PARAGRAPHS, "call()"));
        lines.add(fence);
        return lines;
    }
}
