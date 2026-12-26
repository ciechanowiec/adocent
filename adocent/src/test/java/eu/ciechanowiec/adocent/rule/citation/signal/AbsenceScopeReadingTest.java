package eu.ciechanowiec.adocent.rule.citation.signal;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import java.text.Normalizer;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Absence readings preserve inflections, phrase boundaries and original source positions.
 */
class AbsenceScopeReadingTest {

    private static final String NONE = "scope:none";

    @ParameterizedTest
    @CsvSource(
        {
            "ENGLISH,none", "ENGLISH,nothing", "ENGLISH,NONE", "ENGLISH,NOTHING",
            "POLISH,żaden", "POLISH,żadna", "POLISH,żadne", "POLISH,żadną", "POLISH,żadnej",
            "POLISH,żadnego", "POLISH,żadnemu", "POLISH,żadnym", "POLISH,żadni", "POLISH,żadnych",
            "POLISH,żadnymi", "POLISH,nic", "POLISH,niczego", "POLISH,niczemu", "POLISH,niczym",
            "POLISH,ŻADNEGO", "POLISH,NICZEGO"
        }
    )
    void recognizesAbsenceFormsInBothCitationChecks(Language language, String word) {
        List<SignalMatch> expected = List.of(new SignalMatch(NONE, 1, word.length()));
        String text = "(" + word + ")";
        assertEquals(expected, ClaimSignals.inference(language).in(text));
        assertEquals(expected, ClaimSignals.overreach(language).in(text));
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/citation-absence/qualified.csv", numLinesToSkip = 1)
    void excludesExceptionsAndComparisonIdioms(Language language, String text) {
        assertEquals(List.of(), new UniversalReading(text, language).matches().toList(), text);
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/citation-absence/qualified.csv", numLinesToSkip = 1)
    void retainsOrdinaryAbsenceAfterAnIdiom(Language language, String text) {
        String word = language == Language.ENGLISH ? "nothing" : "nic";
        String combined = text + ". " + word;
        assertEquals(
            List.of(new SignalMatch(NONE, text.length() + 2, word.length())),
            new UniversalReading(combined, language).matches().toList(), combined
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|Nothing, but the gate opened.|Nothing",
            "POLISH|Nic, poza tym brama jest otwarta.|Nic",
            "ENGLISH|Nothing. But the gate opened.|Nothing",
            "POLISH|Nic. Poza tym brama jest otwarta.|Nic",
            "ENGLISH|Nothing buttery remained.|Nothing",
            "POLISH|Nic pozazmysłowego nie istnieje.|Nic"
        }
    )
    void keepsWordsSeparatedFromApparentQualifiers(Language language, String text, String word) {
        assertEquals(
            List.of(new SignalMatch(NONE, 0, word.length())),
            new UniversalReading(text, language).matches().toList()
        );
    }

    @ParameterizedTest
    @CsvSource(
        {
            "ENGLISH,none_found", "POLISH,żaden_id", "ENGLISH,nothing2", "POLISH,niczego2",
            "ENGLISH,nonetheless", "POLISH,niczyj", "ENGLISH,no", "POLISH,nie",
            "ENGLISH,neither", "POLISH,żadnozz", "ENGLISH,zero", "POLISH,zero"
        }
    )
    void leavesIdentifiersAndUnmappedWordsOutsideAbsence(Language language, String text) {
        assertEquals(List.of(), new UniversalReading(text, language).matches().toList());
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void preservesDecomposedWordOffsets(Language language) {
        String word = language == Language.ENGLISH ? "Nothing" : "Żadną";
        String decomposed = Normalizer.normalize(word, Normalizer.Form.NFD);
        assertEquals(
            List.of(new SignalMatch(NONE, 3, decomposed.length())),
            new UniversalReading("  (" + decomposed + ")", language).matches().toList()
        );
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void readsQualifiedPhrasesAcrossLineBreaksAndDecomposedUnicode(Language language) {
        String text = language == Language.ENGLISH ? "nothing\nother than steel" : "nic\ninnego niż stal";
        String decomposed = Normalizer.normalize(text, Normalizer.Form.NFD);
        assertEquals(List.of(), new UniversalReading(decomposed, language).matches().toList());
    }
}
