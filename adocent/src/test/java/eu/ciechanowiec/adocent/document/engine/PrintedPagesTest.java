package eu.ciechanowiec.adocent.document.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/*
 * The pages a document takes once printed, estimated from its sources. What is read here is how the
 * estimate moves with what a document holds and how blocks are set on pages, rather than the exact
 * heights, which the calibration test holds to what the converter prints.
 */
class PrintedPagesTest {

    private static final String SENTENCE = "The client asked for a report that the team wrote in a week. ";

    private static final int PARAGRAPHS = 200;

    private static final int REPEATS = 8;

    private static final int FEWEST = 28;

    private static final int MOST = 32;

    private static final double PRECISION = 1.0e-9;

    private static final double FIGURE = 300;

    private static final String SHORT_PARAGRAPH = "A short paragraph.";

    private static final String TOC = "toc";

    /*
     * Two hundred paragraphs of about five hundred characters each wrap to six lines apiece, which
     * fills about thirty pages of the theme's body text.
     */
    @Test
    void fillsAPageWithAboutAPageOfProse() {
        double estimated = layout(prose(), false).pages(0);
        assertTrue(estimated >= FEWEST && estimated <= MOST, String.valueOf(estimated));
    }

    @Test
    void startsTheBodyOfABookAfterItsTitlePageAndWholeContentsPages() {
        assertEquals(4, new FrontMatter(true, true, true, 100).pages(), PRECISION);
        assertEquals(0, new FrontMatter(true, true, true, 100).height(), PRECISION);
        assertEquals(1, new FrontMatter(true, true, false, 100).pages(), PRECISION);
        assertEquals(0, new FrontMatter(true, false, false, 0).pages(), PRECISION);
    }

    @Test
    void runsTheTitleAndContentsOfAnArticleOnIntoItsBody() {
        assertEquals(0, new FrontMatter(false, true, true, 100).pages(), PRECISION);
        assertEquals(60 + 40 + 100 * 18.6, new FrontMatter(false, true, true, 100).height(), PRECISION);
        assertEquals(60, new FrontMatter(false, true, false, 100).height(), PRECISION);
    }

    @Test
    void listsTheSectionsDownToTheDepthTheDocumentStates() {
        List<Integer> levels = List.of(1, 2, 3, 4, 1, 2);
        List<String> titled = List.of("= Title", "", "== One");
        assertEquals(4, FrontMatter.of(Map.of(TOC, ""), titled, levels).entries());
        assertEquals(5, FrontMatter.of(Map.of(TOC, "", "toclevels", "3"), titled, levels).entries());
        assertEquals(4, FrontMatter.of(Map.of(TOC, "", "toclevels", "deep"), titled, levels).entries());
    }

    @Test
    void readsWhetherTheTitleContentsAndBodyEachStartAPage() {
        List<String> titled = List.of("= Title", ":toc:", "", "== One");
        FrontMatter book = FrontMatter.of(Map.of("doctype", "book", TOC, ""), titled, List.of(1));
        assertTrue(book.paged() && book.titled() && book.contents(), book.toString());
        assertTrue(FrontMatter.of(Map.of("title-page", ""), titled, List.of(1)).paged());
        FrontMatter article = FrontMatter.of(Map.of("doctype", "article"), titled, List.of(1));
        assertFalse(article.paged() || article.contents(), article.toString());
        assertFalse(FrontMatter.of(Map.of(), List.of("= Title", ":notitle:"), List.of()).titled());
        assertFalse(FrontMatter.of(Map.of(), List.of("== Only a section"), List.of(1)).titled());
    }

    /*
     * A listing takes a line of the page for every line it holds, while the same lines inside a
     * comment block are never printed.
     */
    @Test
    void countsAListingAndSkipsACommentBlock() {
        double listed = layout(fenced("----"), false).pages(0);
        double commented = layout(fenced("////"), false).pages(0);
        assertTrue(listed > 2 && commented == 0, listed + " " + commented);
    }

    @Test
    void givesATableRowAsTheHeightOfItsTallestCell() {
        String cell = "| " + SENTENCE.repeat(REPEATS);
        double narrow = layout(List.of("[cols=\"4*\"]", "|===", cell, "| a", "| b", "| c", "|==="), false).pages(0);
        double wide = layout(List.of("[cols=\"1\"]", "|===", cell, "| a", "| b", "| c", "|==="), false).pages(0);
        assertTrue(narrow > wide, narrow + " " + wide);
    }

    @Test
    void weighsTheColumnsOfATableByItsColsAttribute() {
        assertEquals(List.of(1.0, 3.0), TableRows.weighed("1,3"));
        assertEquals(List.of(1.0, 1.0, 1.0), TableRows.weighed("3*"));
        assertEquals(List.of(20.0, 80.0), TableRows.weighed("20%,80%"));
        assertEquals(List.of(1.0, 2.0), TableRows.weighed("1a,2a"));
        assertEquals(List.of(1.0), TableRows.weighed(""));
    }

    @Test
    void startsEveryChapterOfABookOnAPageOfItsOwn() {
        List<String> chapters = List.of("== One", "", SHORT_PARAGRAPH, "", "== Two", "", SHORT_PARAGRAPH);
        assertTrue(layout(chapters, true).pages(0) > 1);
        assertTrue(layout(chapters, false).pages(0) < 1);
    }

    @Test
    void startsANewPageAtAPageBreak() {
        assertTrue(layout(List.of(SHORT_PARAGRAPH, "", "<<<", "", SHORT_PARAGRAPH), false).pages(0) > 1);
        assertTrue(layout(List.of(SHORT_PARAGRAPH, "", SHORT_PARAGRAPH), false).pages(0) < 1);
    }

    @Test
    void keepsASidebarThatFitsOnOnePageOffTheFootOfThePageBeforeIt() {
        List<String> lines = new ArrayList<>(List.of(SENTENCE.repeat(115), ""));
        lines.addAll(List.of("****", SENTENCE.repeat(20), "****"));
        List<String> open = lines.stream().map(line -> "****".equals(line) ? "--" : line).toList();
        assertTrue(layout(lines, false).pages(0) > layout(open, false).pages(0) + 0.2);
    }

    /*
     * Every picture of these sources is given the same height, since no file of one is read here.
     */
    private static double figure(String line) {
        return line.isEmpty() ? 0 : FIGURE;
    }

    private static PageLayout layout(List<String> lines, boolean chapters) {
        return new PageLayout(lines, PrintedPagesTest::figure, chapters);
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
