package eu.ciechanowiec.adocent.rule.prose.reading;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.SourceLine;
import java.nio.file.Path;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * Where a finding lands when the pattern that raised it took the whitespace around the wording.
 *
 * <p>Several of the patterns read the space before or after a word, because that is how they
 * tell the word from the middle of a longer one, and a finding that underlined the space would name
 * a column the defect was not written at. The corpus fixtures cover the ordinary reading, so the
 * three readings checked here are the ones a corpus rarely reaches: a space taken on the left, a
 * space taken on both sides, and a match that is nothing but whitespace.
 */
class ProseLineTest {

    private static final String TEXT = "one two  three";

    private static final String MESSAGE = "objected to";

    @Test
    void placesTheFindingPastTheWhitespaceTheMatchOpensWith() {
        assertEquals(5, raised("\\stwo").span().startColumn());
        assertEquals(7, raised("\\stwo").span().endColumn());
    }

    @Test
    void placesTheFindingBeforeTheWhitespaceTheMatchEndsWith() {
        assertEquals(5, raised("two\\s+").span().startColumn());
        assertEquals(7, raised("two\\s+").span().endColumn());
    }

    @Test
    void placesTheFindingAtTheMatchWhenTheMatchIsNothingButWhitespace() {
        assertEquals(8, raised("\\s+(?=three)").span().startColumn());
        assertEquals(8, raised("\\s+(?=three)").span().endColumn());
    }

    @Test
    void readsTheWordingOfAMatchWithoutTheWhitespaceAroundIt() {
        ProseLine line = line();
        assertEquals("two", line.matched(matched(line, "\\stwo\\s+")));
    }

    private static Finding raised(String pattern) {
        ProseLine line = line();
        return line.found(matched(line, pattern), MESSAGE);
    }

    private static MatchResult matched(ProseLine line, String pattern) {
        return Pattern.compile(pattern)
            .matcher(line.wording())
            .results()
            .findFirst()
            .orElseThrow(() -> new IllegalStateException("Nothing matched %s".formatted(pattern)));
    }

    private static ProseLine line() {
        return new ProseLine(new SourceLine(Path.of("document.adoc"), 3, TEXT), TEXT, TEXT);
    }
}
