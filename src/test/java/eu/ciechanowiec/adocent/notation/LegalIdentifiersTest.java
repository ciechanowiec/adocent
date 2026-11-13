package eu.ciechanowiec.adocent.notation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.regex.MatchResult;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * European Union act numbers are read as whole words in both languages, beside the other identifiers.
 */
class LegalIdentifiersTest {

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            Uchyla dyrektywę 95/46/WE (ogólne rozporządzenie).|95/46/WE
            Rozporządzenie (UE) 2016/679 stosuje się.|(UE) 2016/679
            Rozporządzenie Rady (WE) nr 1/2003 dotyczy konkurencji.|(WE) nr 1/2003
            Council Regulation (EC) No 1/2003 covers competition.|(EC) No 1/2003
            Regulation (EEC) No 1408/71 applies.|(EEC) No 1408/71
            Directive 2006/112/EC sets the rules.|2006/112/EC
            """
    )
    void readsAWholeActNumber(String text, String number) {
        assertEquals(
            List.of(number), new LegalIdentifiers(text).euActNumbers().stream().map(MatchResult::group).toList()
        );
        int start = text.indexOf(number);
        assertTrue(new LegalIdentifiers(text).holds(start, start + number.length()), text);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Lokal przy ul. Szlak 77/222 jest wolny.", "Uchwała Nr XXXVIII/841/13 obowiązuje.",
            "Wynik 20016/679 jest błędny.", "Sprawa nr 1/2003 trwa.", "The ratio 12/2020/x is wrong."
        }
    )
    void readsNoActNumberInOtherNumbers(String text) {
        assertEquals(List.of(), new LegalIdentifiers(text).euActNumbers(), text);
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            Sąd orzekł z 7 marca 2019 r. (III CZP 74/18).|CZP
            Uchwałę ogłoszono w Dz. Urz. Woj. Pom. z 2018 r. poz. 102.|Pom.
            Decyzja DKN.5131.17.2024 nakłada karę.|DKN
            The directive 95/46/EC was repealed.|EC
            """
    )
    void holdsTheLettersOfEachKindOfIdentifier(String text, String letters) {
        int start = text.indexOf(letters);
        assertTrue(new LegalIdentifiers(text).holds(start, start + 1), text);
        assertFalse(new LegalIdentifiers(text).holds(0, 1), text);
    }
}
