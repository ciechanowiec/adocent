package eu.ciechanowiec.adocent.notation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.CodePointText;
import java.util.regex.MatchResult;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.converter.ConvertWith;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Suffix recognition identifies candidates without supplying their title or canonical form.
 */
class ActAbbreviationCandidateTest {

    private static final String REFERENCE = "art. 1";

    @ParameterizedTest
    @ValueSource(strings = {"k.c.", "k.s.h.", "u.f.r.", "p.u.", "KSH", "K.S.H.", "k.s.h", "ż.ł."})
    void recognizesAnImmediateCandidateAtItsOriginalOffsets(String abbreviation) {
        String text = REFERENCE + " " + abbreviation + " reguluje umowę.";
        MatchResult candidate = new ActAbbreviationCandidate(text).after(REFERENCE.length()).orElseThrow();
        assertEquals(abbreviation, candidate.group("abbreviation"));
        assertEquals(REFERENCE.length() + 1, candidate.start("abbreviation"));
        assertEquals(REFERENCE.length() + abbreviation.length() + 1, candidate.end("abbreviation"));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"", " reguluje umowę.", " ustawy", " ksh", ". k.c.", ", k.c.", " tekst k.c.",
            " k.c.wyraz", " k.c.2", " k.c_nazwa", "k.c."}
    )
    void rejectsAnAbsentAmbiguousOrNonadjacentCandidate(String tail) {
        assertTrue(new ActAbbreviationCandidate(REFERENCE + tail).after(REFERENCE.length()).isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {" ", "\n", "\t", "[U+00A0]", "[U+202F]", " \n[U+00A0]"})
    void acceptsUnicodeWhitespaceWithoutChangingTheCandidate(@ConvertWith(CodePointText.class) String space) {
        MatchResult candidate = new ActAbbreviationCandidate(REFERENCE + space + "k.c.")
            .after(REFERENCE.length()).orElseThrow();
        assertEquals("k.c.", candidate.group("abbreviation"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Przepis art. 1 k.c.", "Przepis K.S.H. ", "Przepis k.s.h.[U+00A0]"})
    void recognizesTheAbbreviationOwningTheLastPeriod(@ConvertWith(CodePointText.class) String text) {
        assertTrue(new ActAbbreviationCandidate(text).endsHere());
    }

    @ParameterizedTest
    @ValueSource(strings = {"To przepis.", "Przepis k.c..", "Przepis k.c.!", "Przepis k.c.?", "Przepis k.c. jest."})
    void keepsIndependentSentencePunctuationSeparate(String text) {
        assertFalse(new ActAbbreviationCandidate(text).endsHere());
    }
}
