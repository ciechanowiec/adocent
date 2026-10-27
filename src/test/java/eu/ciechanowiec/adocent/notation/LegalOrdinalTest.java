package eu.ciechanowiec.adocent.notation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Ordinals retain the same identity in numbered sentences and counted dash lists.
 */
class LegalOrdinalTest {

    @ParameterizedTest
    @CsvSource(
        {
            "1,pierwsze", "9,dziewiąte", "10,dziesiąte", "19,dziewiętnaste", "20,dwudzieste",
            "21,dwudzieste pierwsze", "99,dziewięćdziesiąte dziewiąte", "100,setne"
        }
    )
    void preservesTheNumberInEachDeclaredOrdinalShape(int number, String word) {
        assertEquals(word, LegalOrdinal.word(number));
        assertEquals(Optional.of(number), LegalOrdinal.number(word));
    }

    @ParameterizedTest
    @CsvSource({"0,0", "101,101", "-1,-1"})
    void leavesCountsOutsideTheCatalogWithoutAnOrdinal(int number, String word) {
        assertEquals(word, LegalOrdinal.word(number));
        assertEquals(Optional.empty(), LegalOrdinal.number(word));
    }
}
