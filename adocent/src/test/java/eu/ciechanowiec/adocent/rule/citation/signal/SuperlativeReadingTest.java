package eu.ciechanowiec.adocent.rule.citation.signal;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import java.text.Normalizer;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Ranking comparisons preserve distinct meanings, grammatical degree and original source positions.
 */
class SuperlativeReadingTest {

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|largest|rank:size:maximum", "POLISH|największą|rank:size:maximum",
            "ENGLISH|biggest|rank:size:maximum", "POLISH|największych|rank:size:maximum",
            "ENGLISH|smallest|rank:size:minimum", "POLISH|najmniejszym|rank:size:minimum",
            "ENGLISH|fastest|rank:speed:maximum", "POLISH|najszybszemu|rank:speed:maximum",
            "ENGLISH|quickest|rank:speed:maximum", "POLISH|najszybciej|rank:speed:maximum",
            "ENGLISH|slowest|rank:speed:minimum", "POLISH|najwolniejszej|rank:speed:minimum",
            "ENGLISH|SLOWEST|rank:speed:minimum", "POLISH|najwolniej|rank:speed:minimum"
        }
    )
    void preservesOffsetsInNormalizedAndDecomposedWords(Language language, String written, String identity) {
        for (Normalizer.Form form : List.of(Normalizer.Form.NFC, Normalizer.Form.NFD)) {
            String word = Normalizer.normalize(written, form);
            String prose = "  (" + word + ")";
            List<SignalMatch> expected = List.of(new SignalMatch(identity, 3, word.length()));
            assertEquals(expected, ClaimSignals.inference(language).in(prose));
            assertEquals(expected, ClaimSignals.overreach(language).in(prose));
        }
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|large big small fast quick slow", "POLISH|duży wielki mały szybki szybko wolny wolno",
            "ENGLISH|larger bigger smaller faster quicker slower", "POLISH|większy mniejszy szybszy wolniejszy",
            "ENGLISH|fast faster slow slower", "POLISH|szybko szybciej wolno wolniej",
            "ENGLISH|first tenant raid hired", "POLISH|najpierw najemca najazd najęty",
            "ENGLISH|largest_panel biggest2 2smallest", "POLISH|największy_panel największy2 2najmniejszy",
            "ENGLISH|prefastest quickest_runner _slowest", "POLISH|przednajszybszy najszybszy_id _najwolniejszy"
        }
    )
    void leavesOrdinaryDegreesWordsAndIdentifiersOutsideRankingScopes(Language language, String prose) {
        assertEquals(List.of(), ClaimSignals.inference(language).in(prose));
        assertEquals(List.of(), ClaimSignals.overreach(language).in(prose));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|largest smallest fastest slowest",
            "POLISH|największy najmniejszy najszybszy najwolniejszy"
        }
    )
    void keepsEveryDistinctSizeAndSpeedRanking(Language language, String prose) {
        assertEquals(
            List.of("rank:size:maximum", "rank:size:minimum", "rank:speed:maximum", "rank:speed:minimum"),
            ClaimSignals.inference(language).in(prose).stream().map(SignalMatch::name).toList()
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|biggest largest|biggest|rank:size:maximum",
            "POLISH|największą największy|największą|rank:size:maximum",
            "ENGLISH|quickest fastest|quickest|rank:speed:maximum",
            "POLISH|najszybciej najszybszy|najszybciej|rank:speed:maximum"
        }
    )
    void deduplicatesSynonymsAtTheirFirstSourcePosition(
        Language language, String prose, String first, String identity
    ) {
        assertEquals(
            List.of(new SignalMatch(identity, 0, first.length())), ClaimSignals.inference(language).in(prose)
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|largest best|rank:size:maximum|best", "POLISH|największy najlepszy|rank:size:maximum|naj",
            "ENGLISH|slowest highest|rank:speed:minimum|highest",
            "POLISH|najwolniejszy najwyższy|rank:speed:minimum|naj"
        }
    )
    void preservesUnmappedRankingsBesideSharedRankings(Language language, String prose, String first, String second) {
        assertEquals(
            List.of(first, second), ClaimSignals.inference(language).in(prose).stream().map(SignalMatch::name).toList()
        );
    }
}
