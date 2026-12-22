package eu.ciechanowiec.adocent.document.inline;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.OptionalInt;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A bracket inside a passthrough written with plus signs ends no macro, and the same bracket anywhere
 * else in the body does.
 */
class MacroBodyTest {

    @ParameterizedTest
    @ValueSource(
        strings = {
            "<<c>>, clause 4.1: \"+a fixed fee of EUR [...] for the Services+\".]",
            "<<c>>, clause 4.1: \"+a fixed fee of EUR [...\\] for the Services+\".]",
            "See +the table [3] here+ for it.]", "See ++the table [3] here++ for it.]",
            "See +++the table [3] here+++ for it.]", "See the table [3\\] for it.]",
            "<<c>>, p. 1: \"+one [...] two+\"; <<c>>, p. 2: \"+three [...] four+\".]"
        }
    )
    void findsNoBareBracketWhereNothingIsTruncated(String body) {
        assertEquals(OptionalInt.empty(), new MacroBody(body, 0).bare());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "See the table # for the defaults.]", "\"+EUR [...] for it+\", see the table # for the defaults.]",
            "See the table # for \"+EUR [...] of it+\".]", "A sum a+b, see the table # for c+d.]",
            "An unclosed +mark, see the table # for it.]", "An escaped \\+mark, see the table # for it+.]",
            "Spaced + marks, see the table # for + it.]"
        }
    )
    void findsABareBracketOutsideAPassthrough(String body) {
        String written = body.replace("#", "[3]");
        assertEquals(OptionalInt.of(body.indexOf('#')), new MacroBody(written, 0).bare());
    }
}
