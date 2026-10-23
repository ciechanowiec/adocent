package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class DocumentSourceTest {

    private static final Path BOOK = Path.of("book.adoc");

    private static final Path PART = Path.of("part.adoc");

    private static final DocumentSource SOURCE = new DocumentSource(
        List.of(new SourceLine(BOOK, 1, "first"), new SourceLine(BOOK, 7, "second"))
    );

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
}
