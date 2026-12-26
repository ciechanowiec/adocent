package eu.ciechanowiec.adocent.rule.readability;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.text.Normalizer;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * English and Polish prose words keep their boundaries and their spelling in either Unicode encoding.
 */
class ProseWordsTest {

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
            "H2O|2", "123 café 45.6|1", "123 łódź 45,6|1"
        }
    )
    void countsLetterRunsWithoutSplittingTheirAccents(String text, long expected) {
        assertEquals(expected, new ProseWords(Normalizer.normalize(text, Normalizer.Form.NFC)).count());
        assertEquals(expected, new ProseWords(Normalizer.normalize(text, Normalizer.Form.NFD)).count());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {"École reads first|École,reads,first", "Żółw czyta pierwszy|Żółw,czyta,pierwszy"}
    )
    void givesTheWordsOfEitherEncodingInComposedForm(String text, String words) {
        List<String> expected = List.of(words.split(","));
        assertEquals(expected, new ProseWords(Normalizer.normalize(text, Normalizer.Form.NFC)).all());
        assertEquals(expected, new ProseWords(Normalizer.normalize(text, Normalizer.Form.NFD)).all());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "123.45 _ 678 --", "́", "7́ 8̈"})
    void findsNoWordsInNumbersPunctuationOrUnattachedMarks(String text) {
        assertEquals(List.of(), new ProseWords(text).all());
    }
}
