package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.wording.SpanText;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SpanTextTest {

    private static final String PROSE = """
        The first line of it.
        The second line of it.
        The third line of it.
        """;

    @Test
    void readsTheStretchOneSpanCoversInsideOneLine(@TempDir Path root) {
        assertEquals("second", new SpanText(sources(root)).of(Fixtures.span("plain.adoc 2:5-2:10")));
    }

    @Test
    void readsTheStretchOneSpanCoversWholeLineByWholeLine(@TempDir Path root) {
        assertEquals(
            "The second line of it.", new SpanText(sources(root)).of(Fixtures.span("plain.adoc 2:1-2:22"))
        );
    }

    /*
     * An element written over several lines is one element, so the line breaks inside it separate its
     * words rather than belonging to any of them.
     */
    @Test
    void foldsTheLineBreaksOfAStretchOverSeveralLinesIntoSingleSpaces(@TempDir Path root) {
        assertEquals(
            "line of it. The second line of it. The third",
            new SpanText(sources(root)).of(Fixtures.span("plain.adoc 1:11-3:9"))
        );
    }

    /*
     * A span may close at the column a line would have ended at had its last characters not been
     * masked away, so the columns are held inside the line rather than trusted.
     */
    @Test
    void readsAsFarAsTheLineReachesWhenTheSpanClosesBeyondIt(@TempDir Path root) {
        assertEquals("of it.", new SpanText(sources(root)).of(Fixtures.span("plain.adoc 3:16-3:99")));
    }

    @Test
    void readsNothingWhereTheSpanOpensPastTheEndOfTheLine(@TempDir Path root) {
        assertEquals("", new SpanText(sources(root)).of(Fixtures.span("plain.adoc 1:99-1:99")));
    }

    @Test
    void readsNothingOffTheLinesOfAnyFileOtherThanTheOneTheSpanNames(@TempDir Path root) {
        assertEquals("", new SpanText(sources(root)).of(Fixtures.span("elsewhere.adoc 2:1-2:22")));
    }

    private static DocumentSource sources(Path root) {
        return new Fixtures(root).sources(PROSE);
    }
}
