package eu.ciechanowiec.adocent.rule.citation.signal;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import java.math.BigInteger;
import java.util.Optional;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * A number written wholly in words has the value of its one cardinal expression, and any other
 * wording has none.
 */
class SpelledCountTest {

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', value = {
            "POLISH|pięćset dziewięćdziesiąt siedem|597", "POLISH|siedem tysięcy siedemset|7700",
            "POLISH|czternastu|14", "POLISH|dwa miliony|2000000", "ENGLISH|one thousand two hundred fifty|1250",
            "ENGLISH|twenty-five|25", "ENGLISH|three million|3000000"
        }
    )
    void readsTheValueOfOneCompleteCardinalExpression(Language language, String words, long value) {
        assertEquals(Optional.of(BigInteger.valueOf(value)), new SpelledCount(language).value(words));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', value = {
            "POLISH|' '", "POLISH|597", "POLISH|pięćset 97", "POLISH|około sześciuset", "POLISH|oba",
            "POLISH|pięćset złotych", "ENGLISH|about six hundred", "ENGLISH|five and six", "ENGLISH|both"
        }
    )
    void givesNoValueToWordingThatIsNotExactlyOneNumber(Language language, String words) {
        assertEquals(Optional.empty(), new SpelledCount(language).value(words));
    }
}
