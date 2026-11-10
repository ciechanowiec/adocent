package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.memory.BoundedMemory;
import eu.ciechanowiec.adocent.scaling.TimeGrowth;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class DocumentSourceTest {

    private static final Path BOOK = Path.of("book.adoc");

    private static final Path PART = Path.of("part.adoc");

    private static final DocumentSource SOURCE = new DocumentSource(
        List.of(new SourceLine(BOOK, 1, "first"), new SourceLine(BOOK, 7, "second"))
    );

    private static final int FEW_LINES = 250;

    private static final int LOOKUPS = 20_000;

    private static final DocumentSource INCLUDING = new DocumentSource(
        List.of(new SourceLine(BOOK, 1, "first"), new SourceLine(PART, 1, "included"), new SourceLine(BOOK, 3, "last"))
    );

    @Test
    void joinsTheLinesIntoTheTextTheParserReads() {
        assertEquals("first\nsecond", SOURCE.text());
        assertEquals(2, SOURCE.count());
        assertEquals(2, SOURCE.lines().size());
    }

    @Test
    void keepsTheNumberEachLineWasWrittenAt() {
        assertEquals(7, SOURCE.at(2).number());
        assertEquals(new SourceSpan(BOOK, 7, 1, 7, 6), SOURCE.at(2).span());
    }

    @Test
    void refusesALineNumberedBelowTheFirst() {
        FailedRunException refused = assertThrows(FailedRunException.class, () -> SOURCE.at(0));
        assertEquals("The document sources hold no line numbered 0", refused.getMessage());
    }

    @Test
    void refusesALineNumberedPastTheLast() {
        FailedRunException refused = assertThrows(FailedRunException.class, () -> SOURCE.at(3));
        assertEquals("The document sources hold no line numbered 3", refused.getMessage());
    }

    @Test
    void findsTheLineASpanLiesOnByTheFileAndLineItNames() {
        assertEquals(Optional.of("second"), SOURCE.written(new SourceSpan(BOOK, 7, 1, 7, 6)));
        assertEquals(Optional.of("included"), INCLUDING.written(new SourceSpan(PART, 1, 2, 1, 8)));
        assertEquals(Optional.of("first"), INCLUDING.written(new SourceSpan(BOOK, 1, 1, 1, 5)));
    }

    @Test
    void findsNoLineForASpanTheSourcesDoNotHoldWholeOnOneLine() {
        assertEquals(Optional.empty(), SOURCE.written(new SourceSpan(BOOK, 2, 1, 2, 1)));
        assertEquals(Optional.empty(), SOURCE.written(new SourceSpan(PART, 7, 1, 7, 6)));
        assertEquals(Optional.empty(), SOURCE.written(new SourceSpan(BOOK, 1, 1, 7, 2)));
        assertEquals(Optional.empty(), SOURCE.written(new SourceSpan(BOOK, 7, 1, 7, 7)));
    }

    @Test
    void spansAStretchOfOneLineAgainstTheFileItWasWrittenIn() {
        assertEquals(new SourceSpan(BOOK, 7, 2, 7, 4), SOURCE.spanIn(2, 2, 4));
    }

    @Test
    void givesWhereEachLineStartsInTheJoinedText() {
        assertEquals(
            List.of(0, "first\n".length(), "first\nsecond\n".length()), IntStream.rangeClosed(1, 3)
                .mapToObj(SOURCE::offset).toList()
        );
    }

    @Test
    void findsTheLineEachOffsetOfTheJoinedTextLiesOn() {
        String text = SOURCE.text();
        List<Integer> expected = IntStream.rangeClosed(0, text.length())
            .mapToObj(offset -> text.substring(0, offset).split("\n", -1).length).toList();
        assertEquals(
            expected, IntStream.rangeClosed(0, text.length()).mapToObj(SOURCE::lineAt).toList()
        );
    }

    @Test
    void findsTheFirstLineForAnOffsetBeforeTheText() {
        assertEquals(1, SOURCE.lineAt(-1));
    }

    @Test
    void findsTheLastLineForAnOffsetPastTheText() {
        assertEquals(2, SOURCE.lineAt(SOURCE.text().length() + 2));
    }

    @Test
    void refusesTheStartOfALineBeforeTheFirst() {
        FailedRunException refused = assertThrows(FailedRunException.class, () -> SOURCE.offset(0));
        assertEquals("The document sources hold no line numbered 0", refused.getMessage());
    }

    @Test
    void refusesTheStartOfALinePastTheOneAfterTheLast() {
        FailedRunException refused = assertThrows(FailedRunException.class, () -> SOURCE.offset(4));
        assertEquals("The document sources hold no line numbered 4", refused.getMessage());
    }

    @Test
    void equalsAnotherSourceHoldingTheSameLines() {
        DocumentSource copy = new DocumentSource(new ArrayList<>(SOURCE.lines()));
        assertEquals(SOURCE, copy);
        assertEquals(SOURCE.hashCode(), copy.hashCode());
    }

    @Test
    void differsFromASourceHoldingOtherLines() {
        assertNotEquals(SOURCE, INCLUDING);
        assertNotEquals(SOURCE, new DocumentSource(SOURCE.lines().subList(0, 1)));
    }

    @Test
    void differsFromASourceWhoseLinesHashAlike() {
        DocumentSource first = new DocumentSource(List.of(new SourceLine(BOOK, 1, "Aa")));
        DocumentSource second = new DocumentSource(List.of(new SourceLine(BOOK, 1, "BB")));
        assertEquals(first.hashCode(), second.hashCode());
        assertNotEquals(first, second);
    }

    @Test
    void differsFromWhatIsNoSource() {
        Object lines = SOURCE.lines();
        assertNotEquals(SOURCE, lines);
    }

    @Test
    void namesItsLinesWhenWritten() {
        assertTrue(SOURCE.toString().contains("second"));
    }

    @Test
    void isRememberedAsQuicklyWhenItHoldsManyLines() {
        new TimeGrowth("Remembering a source by its lines", FEW_LINES).assertConstant(
            (count, _) -> lookups(count)
        );
    }

    private static Runnable lookups(int count) {
        DocumentSource source = new DocumentSource(
            IntStream.rangeClosed(1, count).mapToObj(number -> new SourceLine(BOOK, number, "line " + number)).toList()
        );
        BoundedMemory<DocumentSource, Integer> memory = BoundedMemory.ofDocuments();
        return () -> IntStream.range(0, LOOKUPS).forEach(_ -> memory.recalled(source, DocumentSource::count));
    }
}
