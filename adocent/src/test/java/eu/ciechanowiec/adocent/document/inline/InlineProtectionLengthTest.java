package eu.ciechanowiec.adocent.document.inline;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Protected spans retain their boundaries at document scale without recursive regex stack growth.
 */
class InlineProtectionLengthTest {

    private static final int REPETITIONS = 4096;

    private static final String PAYLOAD = "retained ".repeat(REPETITIONS);

    @Test
    void masksALongPassthroughWithoutChangingTheFollowingReferenceOrItsColumns() {
        String quoted = PAYLOAD.strip();
        String source = "\"+" + quoted + "+\" <<actual>>";
        String expected = "\"" + " ".repeat(quoted.length() + 2) + "\" <<actual>>";
        assertEquals(expected, AnchorDeclarations.withoutPassthrough(source));
    }

    @Test
    void skipsALongCodeSpanWithoutHidingTheFollowingFootnote() {
        String source = "`" + PAYLOAD + "footnote:ignored[Text.]` A claim.footnote:actual[Text.]";
        assertEquals(
            List.of("actual"), FootnoteMarkup.in(source).stream().map(FootnoteOccurrence::identifier).toList()
        );
    }
}
