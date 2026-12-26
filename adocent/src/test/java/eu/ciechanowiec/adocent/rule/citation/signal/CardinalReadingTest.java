package eu.ciechanowiec.adocent.rule.citation.signal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import eu.ciechanowiec.adocent.facts.Language;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Complete quantities retain their value, grammatical forms and original source spans.
 */
class CardinalReadingTest {

    private static final Pattern VALUES = Pattern.compile(",");

    @ParameterizedTest
    @CsvFileSource(resources = "/citation-counts/cardinals.csv", numLinesToSkip = 1)
    void readsTheCompleteInteger(Language language, String written, String expected) {
        assertEquals(List.of("count:" + expected), names(written, language), written);
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|two and three|2,3", "POLISH|dwa i trzy|2,3",
            "ENGLISH|one hundred and two hundred|100,200", "POLISH|sto i dwieście|100,200",
            "ENGLISH|17 23|17,23", "POLISH|17 23|17,23",
            "ENGLISH|one thousand and three hundred and five|1305", "POLISH|tysiąc trzysta pięć|1305",
            "ENGLISH|one million and two million|1000000,2000000", "POLISH|milion i dwa miliony|1000000,2000000",
            "ENGLISH|two hundred and thousand|200,1000", "POLISH|dwieście i tysiąc|200,1000"
        }
    )
    void distinguishesCompoundsFromEnumerations(Language language, String text, String values) {
        assertEquals(VALUES.splitAsStream(values).map(value -> "count:" + value).toList(), names(text, language));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|both", "POLISH|oba", "POLISH|obie", "POLISH|obu", "POLISH|oboma",
            "POLISH|obydwa", "POLISH|obydwie", "POLISH|obydwu", "POLISH|obydwaj", "POLISH|obydwoje",
            "POLISH|obojga", "POLISH|obydwiema", "ENGLISH|BOTH", "POLISH|OBU"
        }
    )
    void preservesBothAsItsOwnScope(Language language, String text) {
        assertEquals(List.of("scope:both"), names(text, language));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|several hundred", "POLISH|kilka tysięcy",
            "ENGLISH|hundreds", "POLISH|tysiące", "ENGLISH|millions", "POLISH|milionów",
            "ENGLISH|half a dozen", "POLISH|pół tuzina",
            "ENGLISH|a quarter million", "POLISH|ćwierć miliona",
            "ENGLISH|three and a half", "POLISH|trzy i pół",
            "ENGLISH|two hundred hundred", "POLISH|dwa trzy",
            "ENGLISH|two tysiące", "POLISH|dwa thousand",
            "ENGLISH|minus five", "POLISH|minus pięć",
            "ENGLISH|three point five", "POLISH|trzy przecinek pięć",
            "ENGLISH|twenty zero", "POLISH|dwadzieścia zero",
            "ENGLISH|twenty twelve", "POLISH|dwadzieścia dwanaście",
            "ENGLISH|two hundred 150", "POLISH|dwieście 150"
        }
    )
    void suppliesNoExactValueFromUncertainOrUnsupportedExpressions(Language language, String text) {
        assertFalse(names(text, language).stream().anyMatch(name -> name.matches("count:[0-9]+")), text);
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|- 7 processors|7", "POLISH|- 7 procesorów|7",
            "ENGLISH|about three|3", "POLISH|około trzech|3",
            "ENGLISH|more than eight|8", "POLISH|więcej niż ośmiu|8",
            "ENGLISH|three or so|3", "POLISH|mniej więcej trzy|3"
        }
    )
    void preservesCountOccurrencesBesideListDashesAndQualifiers(Language language, String text, String value) {
        assertEquals(List.of("count:" + value), names(text, language));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|2026-10-14", "POLISH|2026-10-14",
            "ENGLISH|14 October 2026", "POLISH|14 października 2026 r.",
            "ENGLISH|09:42:30", "POLISH|09:42:30",
            "ENGLISH|v3.2.1", "POLISH|v3.2.1",
            "ENGLISH|12.5", "POLISH|12,5",
            "ENGLISH|Festival 2027", "POLISH|Festiwal 2027",
            "ENGLISH|ITEM-143", "POLISH|ITEM-143",
            "ENGLISH|two-factor authentication", "POLISH|two-factor",
            "ENGLISH|twenty-one-factor", "POLISH|dwa-czynniki"
        }
    )
    void preservesNonCountAndTechnicalModifierExclusions(Language language, String text) {
        assertEquals(List.of(), names(text, language), text);
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {"ENGLISH|twenty-one|count:21", "POLISH|dwudziestu jeden|count:21"}
    )
    void locatesTheWholeWrittenQuantity(Language language, String number, String identity) {
        String prefix = language == Language.ENGLISH ? "The count is " : "Liczba wynosi ";
        CountMatch match = new CountReading(prefix + number + ".", language, language == Language.POLISH)
            .matches().getFirst();
        assertEquals(identity, match.signal().name());
        assertEquals(prefix.length(), match.signal().offset());
        assertEquals(number.length(), match.signal().length());
    }

    private static List<String> names(String written, Language language) {
        return new CountReading(written, language, language == Language.POLISH).matches().stream()
            .map(count -> count.signal().name()).toList();
    }
}
