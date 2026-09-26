package eu.ciechanowiec.adocent.rule.wording;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/**
 * The readings of a heading line that the fixtures of the two heading rules cannot show.
 *
 * <p>A fixture proves what a rule says about a document, and every heading a fixture can write is a
 * heading the document really has. What a fixture cannot write is a line the masked reading blanked
 * out while the written reading still opens with equals signs, which is what a heading standing
 * inside a verbatim block looks like from here, so that reading is held to here instead.
 */
class WordedHeadingTest {

    private static final Path FILE = Path.of("document.adoc");

    private static final int LINE = 7;

    private static final int SECTION = 2;

    private static final int CONTENT = 4;

    @Test
    void readsTheLevelAndTheColumnOffTheLineItsAuthorWrote() {
        WordedHeading heading = read("== Configuring the cache").orElseThrow();
        assertEquals(SECTION, heading.level());
        assertEquals(CONTENT, heading.column());
        assertEquals("Configuring the cache", heading.wording());
    }

    @Test
    void readsNoHeadingOffALineThatIsNotOne() {
        assertEquals(Optional.empty(), read("The cache is configured here."));
    }

    @Test
    void readsNoHeadingOffALineTheMaskedReadingBlankedOut() {
        SourceLine written = new SourceLine(FILE, LINE, "== Configuring the cache");
        SourceLine masked = new SourceLine(FILE, LINE, " ".repeat(written.text().length()));
        assertTrue(WordedHeading.of(written, masked).isEmpty());
    }

    @Test
    void placesAFindingOverEveryColumnTheContentCovers() {
        WordedHeading heading = read("== Configuring the cache").orElseThrow();
        Finding raised = heading.found("Said.");
        assertEquals(
            new SourceSpan(FILE, LINE, CONTENT, LINE, "== Configuring the cache".length()),
            raised.span()
        );
        assertEquals("Said.", raised.message());
    }

    private static Optional<WordedHeading> read(String text) {
        SourceLine line = new SourceLine(FILE, LINE, text);
        return WordedHeading.of(line, line);
    }
}
