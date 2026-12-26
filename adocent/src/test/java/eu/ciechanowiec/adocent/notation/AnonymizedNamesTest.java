package eu.ciechanowiec.adocent.notation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.regex.MatchResult;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Initials and the anonymization marker are read in both languages, and nothing else is.
 */
class AnonymizedNamesTest {

    private static final int ELLIPSIS = 0x2026;

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            Gmina Ł. pozwała W. A. o zapłatę.|Ł.,W. A.
            Sąd przesłuchał J.K. i Jana K. w sprawie.|J.K.,K.
            The court heard J.K. and A. B. in person.|J.K.,A. B.
            Claimant J. sued the landlord.|J.
            """
    )
    void readsEachRunOfInitials(String text, String runs) {
        assertEquals(
            List.of(runs.split(",")), new AnonymizedNames(text).initials().stream().map(MatchResult::group).toList()
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Pismo V.565.75.2017.GH wysłano.", "Spółka Biotechna sp. z o.o. działa.", "Ust. 1 stosuje się.",
            "Wersja A2. działa.", "The value is 5 m. long.", "Add an index.A to it."
        }
    )
    void readsNoInitialInsideOtherNotation(String text) {
        assertEquals(List.of(), new AnonymizedNames(text).initials(), text);
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            Prezydent Miasta Ł. z 2020 r. wydał decyzję.|true
            Lokal leży w W. Sąd uznał roszczenie.|false
            The flat in W. was let.|true
            The flat is in W. The court agreed.|false
            """
    )
    void continuesASentenceOnlyBeforeALowercaseWord(String text, boolean continued) {
        assertEquals(continued, !new AnonymizedNames(text).continuations().isEmpty(), text);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Kancelaria (...) w S. działa.", "Kancelaria (%s) w S. działa.", "The office (%s) works."})
    void readsTheMarkerAsAName(String written) {
        String text = written.formatted(Character.toString(ELLIPSIS));
        int marker = text.indexOf('(');
        assertTrue(new AnonymizedNames(text).marks(marker, marker + 1), text);
        assertTrue(AnonymizedNames.endsIn(text.substring(0, text.indexOf(')') + 2)), text);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Zob. (str. 5) dalej.", "See (p. 5) below.", "Wynik (5...) jest niepełny."})
    void readsNoMarkerInOtherParentheses(String text) {
        int marker = text.indexOf('(');
        assertFalse(new AnonymizedNames(text).marks(marker, marker + 1), text);
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            'spółki O. '|true
            'spółki J.K. '|true
            'spółki ZNAK '|false
            'umowę ze '|false
            'wersji A2. '|false
            """
    )
    void endsInANameOnlyAfterAnInitialOrAMarker(String before, boolean named) {
        assertEquals(named, AnonymizedNames.endsIn(before), before);
    }
}
