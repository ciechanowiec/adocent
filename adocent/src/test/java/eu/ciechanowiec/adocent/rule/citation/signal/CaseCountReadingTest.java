package eu.ciechanowiec.adocent.rule.citation.signal;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Case numbers label proceedings and never supply quantity evidence in either language.
 */
class CaseCountReadingTest {

    @ParameterizedTest
    @EnumSource(Language.class)
    void excludesEveryRecognizedFamilyWhileRetainingNeighboringDigitQuantities(Language language) {
        for (
            String signature : List.of(
                "III CZP 74/18", "I ACa 456/20", "II SA/Wa 1234/21", "II FSK 789/19", "SK 12/20",
                "KIO 123/25", "ASD 5/19", "I D 1/21", "C-106/16", "C-12/25 PPU", "T-12/25 RENV",
                "WA.XIII NS-REJ.KRS/061137/25/001", "BI.XII Ns-Rej. KRS 777/03/108"
            )
        ) {
            assertSignatureQuantities(signature, language);
        }
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void keepsMalformedRomanSignatureNumbersAsIdentifiers(Language language) {
        assertEquals(List.of(), new CountReading("IIV CZP 74/18", language, false).matches());
        assertEquals(2, new CountReading("210 (IIV CZP 74/18) 211", language, false).matches().size());
        assertEquals(List.of(), new CountReading("IV CZP 74/18", language, false).matches());
        assertEquals(List.of(), new CountReading("MMMM CZP 74/18", language, false).matches());
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void keepsUnknownRepertoriesAndOrdinaryNumbers(Language language) {
        assertEquals(2, new CountReading("XYZ 74/18", language, false).matches().size());
        assertEquals(1, new CountReading("210", language, false).matches().size());
        String quantity = language == Language.POLISH ? "dwieście dziesięć" : "two hundred ten";
        List<CountMatch> found = new CountReading("(III CZP 74/18) " + quantity, language, false).matches();
        assertEquals(1, found.size());
        assertEquals("count:210", found.getFirst().signal().name());
    }

    private static void assertSignatureQuantities(String signature, Language language) {
        assertEquals(List.of(), new CountReading(signature, language, false).matches(), signature);
        List<CountMatch> found = new CountReading("210 (" + signature + ") 211", language, false).matches();
        assertEquals(2, found.size(), signature);
        assertEquals("count:210", found.getFirst().signal().name());
        assertEquals("count:211", found.getLast().signal().name());
    }
}
