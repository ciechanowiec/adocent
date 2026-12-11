package eu.ciechanowiec.adocent.rule.structure.reading;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.text.Normalizer;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * English and Polish words retain their boundaries in either Unicode encoding.
 */
class StructuralWordsTest {

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "naïve|1", "właściwości|1", "coöperate|1", "bezpieczeństwo|1",
            "résumé café naïve|3", "źródło łódź żółć|3",
            "NAÏVE RÉSUMÉ|2", "WŁAŚCIWOŚCI ŹRÓDŁA|2",
            "plain words|2", "zwykłe słowa|2",
            "re-entry|2", "biało-czerwony|2",
            "naïve,résumé|2", "łódź,źródło|2",
            "naïve_2032_résumé|2", "łódź_2032_źródło|2",
            "H2O|2", "123 café 45.6|1", "123 łódź 45,6|1"
        }
    )
    void countsLetterRunsWithoutSplittingTheirAccents(String text, long expected) {
        assertEquals(expected, new StructuralWords(Normalizer.normalize(text, Normalizer.Form.NFC)).count());
        assertEquals(expected, new StructuralWords(Normalizer.normalize(text, Normalizer.Form.NFD)).count());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "123.45 _ 678 --", "́", "7́ 8̈"})
    void countsNoWordsInNumbersPunctuationOrUnattachedMarks(String text) {
        assertEquals(0, new StructuralWords(text).count());
    }
}
