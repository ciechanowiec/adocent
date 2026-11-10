package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class SourceFragmentTest {

    private static final Path BOOK = Path.of("book.adoc");

    private static final Path PART = Path.of("part.adoc");

    private static final int OPENING = 7;

    private static final int LAST_LINE = 3;

    private static final int FEW_LINES = 500;

    private static final int MANY_LINES = 2000;

    /*
     * Four times the lines take about four times as long when each offset finds its line directly,
     * and about sixteen times as long when each offset reads every line of the fragment again.
     */
    private static final double LINEAR_GROWTH = 9;

    private static final DocumentSource SOURCE = new DocumentSource(
        List.of(
            new SourceLine(BOOK, 1, "Alpha beta"), new SourceLine(BOOK, 2, "gamma delta"),
            new SourceLine(PART, 1, "included"), new SourceLine(BOOK, LAST_LINE, "omega")
        )
    );

    private static final SourceFragment FRAGMENT = new SourceFragment(SOURCE, 1, OPENING, 4, LAST_LINE);

    @Test
    void readsTheFragmentFromItsFirstColumnToItsLastColumn() {
        assertEquals("beta\ngamma delta\nincluded\nome", FRAGMENT.raw());
    }

    @Test
    void placesAnOffsetOfTheFirstLineFromTheColumnTheFragmentStartsAt() {
        assertEquals(new SourceSpan(BOOK, 1, OPENING, 1, "Alpha beta".length()), FRAGMENT.spanOf(0, "beta".length()));
    }

    @Test
    void placesAnOffsetOfALaterLineFromTheStartOfThatLine() {
        int gamma = FRAGMENT.raw().indexOf("gamma");
        assertEquals(new SourceSpan(BOOK, 2, 1, 2, "gamma".length()), FRAGMENT.spanOf(gamma, gamma + "gamma".length()));
    }

    @Test
    void placesAnOffsetOfAnIncludedLineInTheFileItWasWrittenIn() {
        int included = FRAGMENT.raw().indexOf("included");
        assertEquals(
            new SourceSpan(PART, 1, 1, 1, "included".length()),
            FRAGMENT.spanOf(included, included + "included".length())
        );
    }

    @Test
    void cutsAStretchShortWhereItsFileGivesWayToAnIncludedOne() {
        int included = FRAGMENT.raw().indexOf("included");
        assertEquals(
            new SourceSpan(BOOK, 1, OPENING, 2, "gamma delta".length()), FRAGMENT.spanOf(0, included + 2)
        );
    }

    @Test
    void placesAnOffsetPastTheEndOnTheLastLine() {
        int past = FRAGMENT.raw().length() + OPENING;
        int column = past - FRAGMENT.raw().lastIndexOf('\n');
        assertEquals(new SourceSpan(BOOK, LAST_LINE, column, LAST_LINE, column), FRAGMENT.spanOf(past, past + 1));
    }

    @Test
    void placesAnOffsetOfAOneLineFragmentFromItsFirstColumn() {
        SourceFragment delta = new SourceFragment(SOURCE, 2, OPENING, 1, "gamma delta".length());
        assertEquals(new SourceSpan(BOOK, 2, OPENING, 2, "gamma delta".length()), delta.spanOf(0, "delta".length()));
    }

    @Test
    void spansTheWholeFragment() {
        assertEquals(new SourceSpan(BOOK, 1, OPENING, 2, "gamma delta".length()), FRAGMENT.span());
    }

    @Test
    void placesTheOffsetsOfALongFragmentInTimeGrowingWithItsLength() {
        double growth = WorkGrowth.ratio(SourceFragmentTest::placing, FEW_LINES, MANY_LINES);
        assertTrue(
            growth < LINEAR_GROWTH,
            "Placing %d lines took %.1f times as long as %d".formatted(MANY_LINES, growth, FEW_LINES)
        );
    }

    private static Runnable placing(int count) {
        DocumentSource source = new DocumentSource(
            IntStream.rangeClosed(1, count).mapToObj(number -> new SourceLine(BOOK, number, "line " + number)).toList()
        );
        SourceFragment whole = new SourceFragment(source, 1, 1, count, source.at(count).text().length());
        return () -> IntStream.rangeClosed(1, count).map(source::offset)
            .forEach(offset -> whole.spanOf(offset, offset + 1));
    }
}
