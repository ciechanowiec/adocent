package eu.ciechanowiec.adocent.rule.citation.signal;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Ability recognition preserves its two grammatical forms, sentence boundaries and source offsets.
 */
class AnyoneReadingTest {

    private static final String EACH = "scope:each";

    private static final Pattern ENGLISH_PERSON = Pattern.compile("(?i)anyone|anybody");

    private static final Pattern POLISH_PERSON = Pattern.compile("(?iuU)każd[\\p{L}\\p{M}]*");

    @ParameterizedTest
    @CsvFileSource(resources = "/citation-ability/equivalent.csv", numLinesToSkip = 1)
    void preservesUniversalScopeAndLocationsInBothLanguages(String english, String polish) {
        verifySignal(english, Language.ENGLISH, ENGLISH_PERSON);
        verifySignal(polish, Language.POLISH, POLISH_PERSON);
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/citation-ability/unmapped.csv", numLinesToSkip = 1)
    void leavesUnsupportedEnglishFormsUnmapped(String written) {
        assertEquals(List.of(), new AnyoneReading(written, Language.ENGLISH).matches().toList(), written);
        assertEquals(
            List.of(), new AnyoneReading(written.toUpperCase(Locale.ROOT), Language.ENGLISH).matches().toList(), written
        );
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/citation-ability/equivalent.csv", numLinesToSkip = 1)
    void limitsTheAdditionalEnglishConstructionToEnglish(String english, String polish) {
        assertEquals(List.of(), new AnyoneReading(english, Language.POLISH).matches().toList());
        assertEquals(List.of(), new AnyoneReading(polish, Language.POLISH).matches().toList());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Can anybody open the box? |Anyone can open the box.|Anyone",
            "Not anybody can enter. |The box can be opened by anyone.|anyone",
            "If anybody can enter, call me. |Anyone can open the box.|Anyone",
            "Résumé. |The box can be opened by anybody.|anybody"
        }
    )
    void readsALaterAssertionWithoutBorrowingAnEarlierQuestionOrCondition(
        String prefix, String sentence, String person
    ) {
        String wording = Normalizer.normalize(prefix + " " + sentence, Normalizer.Form.NFD);
        int offset = wording.lastIndexOf(person);
        assertEquals(
            List.of(new SignalMatch(EACH, offset, person.length())),
            new AnyoneReading(wording, Language.ENGLISH).matches().toList()
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "The note doubts that claim, e.g. anyone can open the box.",
            "The note asks whether the box can be opened by anybody, e.g. visitors.",
            "Anyone can. The box opens.",
            "The box can be opened. By anybody."
        }
    )
    void refusesToAssembleAssertionsAcrossSentenceOrAbbreviationBoundaries(String wording) {
        assertEquals(List.of(), new AnyoneReading(wording, Language.ENGLISH).matches().toList(), wording);
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {"Anyone|Anybody", "Anybody|Anyone"}
    )
    void retainsEachOccurrenceUntilClaimSignalsDeduplicatesItsScope(String first, String second) {
        String sentence = first + " can open the box.";
        String wording = sentence + " " + second + " can enter.";
        SignalMatch initial = new SignalMatch(EACH, 0, first.length());
        assertEquals(
            List.of(initial, new SignalMatch(EACH, sentence.length() + 1, second.length())),
            new AnyoneReading(wording, Language.ENGLISH).matches().toList()
        );
        assertEquals(List.of(initial), ClaimSignals.inference(Language.ENGLISH).in(wording));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "'Anyone can\nopen the box.'|Anyone",
            "'The box can\nbe opened by anybody.'|anybody",
            "'The box can be opened\nby anyone.'|anyone"
        }
    )
    void permitsLineWrappingWithinOneAffirmativeSentence(String wording, String person) {
        assertEquals(
            List.of(new SignalMatch(EACH, wording.indexOf(person), person.length())),
            new AnyoneReading(wording, Language.ENGLISH).matches().toList()
        );
    }

    private static void verifySignal(String wording, Language language, Pattern person) {
        String written = "  " + Normalizer.normalize(wording, Normalizer.Form.NFD);
        MatchResult occurrence = person.matcher(wording).results().findFirst().orElseThrow();
        String normalized = Normalizer.normalize(occurrence.group(), Normalizer.Form.NFD);
        SignalMatch expected = new SignalMatch(EACH, written.indexOf(normalized), normalized.length());
        assertEquals(List.of(expected), ClaimSignals.inference(language).in(written));
        assertEquals(List.of(expected), ClaimSignals.overreach(language).in(written));
    }
}
