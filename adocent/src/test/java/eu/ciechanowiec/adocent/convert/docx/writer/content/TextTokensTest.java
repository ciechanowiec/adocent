package eu.ciechanowiec.adocent.convert.docx.writer.content;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Characters;
import eu.ciechanowiec.adocent.convert.docx.writer.body.SoftBreak;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Space;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Text of the source is read as words, spaces and line ends.
 */
class TextTokensTest {

    private static final String NO_BREAK = Character.toString(0xA0);

    @Test
    void readsAStretchOfSpacesAndTabsAsOneSpace() {
        assertEquals(
            List.of(new Characters("a"), new Space(), new Characters("b")), TextTokens.of("a \t  b").items()
        );
    }

    @Test
    void readsAStretchHoldingALineEndAsALineEnd() {
        assertEquals(
            List.of(new Characters("a"), new SoftBreak(), new Characters("b"), new SoftBreak()),
            TextTokens.of("a \n b\r").items()
        );
    }

    @Test
    void keepsANoBreakSpaceInsideItsWord() {
        assertEquals(List.of(new Characters("a" + NO_BREAK + "b")), TextTokens.of("a" + NO_BREAK + "b").items());
    }

    @Test
    void readsNothingAsNothing() {
        assertEquals(List.of(), TextTokens.of("").items());
    }
}
