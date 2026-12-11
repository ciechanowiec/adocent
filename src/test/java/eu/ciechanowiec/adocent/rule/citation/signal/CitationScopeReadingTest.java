package eu.ciechanowiec.adocent.rule.citation.signal;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import java.text.Normalizer;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Universal identities and grammatical superlatives retain word boundaries and diagnostic positions.
 */
class CitationScopeReadingTest {

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|each|scope:each", "ENGLISH|every|scope:each", "ENGLISH|all|scope:all",
            "ENGLISH|EACH|scope:each", "ENGLISH|EVERY|scope:each", "ENGLISH|ALL|scope:all",
            "POLISH|każdy|scope:each", "POLISH|każda|scope:each", "POLISH|każde|scope:each",
            "POLISH|każdą|scope:each", "POLISH|każdej|scope:each", "POLISH|każdego|scope:each",
            "POLISH|każdemu|scope:each", "POLISH|każdym|scope:each", "POLISH|KAŻDĄ|scope:each",
            "POLISH|wszystek|scope:all", "POLISH|wszystka|scope:all", "POLISH|wszystko|scope:all",
            "POLISH|wszystkie|scope:all", "POLISH|wszystkich|scope:all", "POLISH|wszystkimi|scope:all",
            "POLISH|wszystkim|scope:all", "POLISH|wszyscy|scope:all", "POLISH|WSZYSCY|scope:all"
        }
    )
    void recognizesUniversalWordsAndTheirInflections(Language language, String written, String identity) {
        assertEquals(List.of(identity), names(written, language));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|alloy", "POLISH|wszystko2", "ENGLISH|small", "POLISH|przedkażdym",
            "ENGLISH|everyday", "POLISH|każdy_id", "ENGLISH|each_record", "POLISH|wszystkie_id",
            "ENGLISH|any", "POLISH|dowolny", "ENGLISH|anyone", "POLISH|ktokolwiek"
        }
    )
    void rejectsSubstringsIdentifiersAndUnmappedFreeChoiceWords(Language language, String written) {
        assertEquals(List.of(), names(written, language));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|first", "POLISH|najpierw", "ENGLISH|tenant", "POLISH|najemca",
            "ENGLISH|raid", "POLISH|najazd", "ENGLISH|hired", "POLISH|najęty",
            "ENGLISH|invade", "POLISH|najechać", "ENGLISH|FIRST", "POLISH|NAJPIERW"
        }
    )
    void leavesOrdinaryWordsOutsideSuperlativeScope(Language language, String written) {
        assertEquals(List.of(), names(written, language));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|largest|rank:size:maximum", "POLISH|największy|rank:size:maximum",
            "ENGLISH|smallest|rank:size:minimum", "POLISH|najmniejszą|rank:size:minimum",
            "ENGLISH|highest|highest", "POLISH|najwyższych|naj",
            "ENGLISH|lowest|lowest", "POLISH|najniżej|naj",
            "ENGLISH|worst|worst", "POLISH|najgorszym|naj",
            "ENGLISH|best|best", "POLISH|najlepiej|naj"
        }
    )
    void preservesActualAdjectiveAndAdverbSuperlatives(Language language, String written, String identity) {
        assertEquals(List.of(identity), names(written, language));
    }

    @ParameterizedTest
    @ValueSource(strings = {"najquorblniejszy", "najpóźniej", "najprawdopodobniej"})
    void retainsUnknownCandidatesAndExistingPolishSuperlativeReadings(String written) {
        assertEquals(List.of("naj"), names(written, Language.POLISH));
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void deduplicatesEquivalentWordsAtTheirFirstPosition(Language language) {
        String written = language == Language.ENGLISH ? "Each lamp and every cover" : "Każda lampa i każda osłona";
        SignalMatch first = ClaimSignals.inference(language).in(written).getFirst();
        assertEquals(List.of("scope:each"), names(written, language));
        assertEquals(0, first.offset());
        assertEquals(written.indexOf(' '), first.length());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {"ENGLISH|Every|scope:each", "POLISH|Każdą|scope:each", "ENGLISH|All|scope:all",
            "POLISH|Wszystką|scope:all"}
    )
    void preservesOriginalOffsetsForDecomposedUnicode(Language language, String written, String identity) {
        String decomposed = Normalizer.normalize(written, Normalizer.Form.NFD);
        assertEquals(
            List.of(new SignalMatch(identity, 3, decomposed.length())),
            ClaimSignals.inference(language).in("  (" + decomposed + ")")
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"najęty", "najpierw", "najemca"})
    void readsKnownNonSuperlativesWithDecomposedUnicode(String written) {
        assertEquals(List.of(), names(Normalizer.normalize(written, Normalizer.Form.NFD), Language.POLISH));
    }

    private static List<String> names(String written, Language language) {
        return ClaimSignals.inference(language).in(written).stream().map(SignalMatch::name).toList();
    }
}
