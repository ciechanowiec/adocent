package eu.ciechanowiec.adocent.notation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.function.Predicate;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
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

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            Sąd orzekł z 7 marca 2019 r. (III CZP 74/18).|CZP
            Uchwałę ogłoszono w Dz. Urz. Woj. Pom. z 2018 r. poz. 102.|Pom.
            Decyzja DKN.5131.17.2024 nakłada karę.|DKN
            The directive 95/46/EC was repealed.|EC
            Council Regulation (EC) No 1/2003 covers competition.|EC
            """
    )
    void holdsAnIdentifierOfALaterParagraphAtItsOffsetInTheWholeText(String paragraph, String letters) {
        String text = "Chapter 3 opens.\n\nIt names no identifier.\n \t\nRozdział 4.\n" + paragraph + "\n\nThe end.";
        int start = text.indexOf(letters);
        assertTrue(new LegalIdentifiers(text).holds(start, start + letters.length()), text);
        assertFalse(new LegalIdentifiers(text).holds(text.indexOf("Rozdział"), start + letters.length()), text);
        assertFalse(new LegalIdentifiers(text).holds(0, 1), text);
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            Ustawę ogłoszono w Dz. U.|z 2020 r. poz. 5.|U.
            Sąd orzekł (III CZP|74/18).|CZP
            """
    )
    void holdsAnIdentifierBrokenOnlyByALineBreak(String before, String after, String letters) {
        String text = before + "\n" + after;
        int start = text.lastIndexOf(letters);
        assertTrue(new LegalIdentifiers(text).holds(start, start + letters.length()), text);
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            Ustawę ogłoszono w Dz. U.|z 2020 r. poz. 5.|U.
            Sąd orzekł (III CZP|74/18).|CZP
            The court ruled in (III CZP|74/18).|CZP
            """
    )
    void readsNoIdentifierAcrossABlankLine(String before, String after, String letters) {
        String text = before + "\n \n" + after;
        int start = text.lastIndexOf(letters);
        assertFalse(new LegalIdentifiers(text).holds(start, start + letters.length()), text);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Sąd Najwyższy (III CZP) orzekł.", "Decyzja DKN nakłada karę.", "Regulation (EC) No applies.",
            "The directive (EC) was repealed."
        }
    )
    void holdsNothingInATextWithoutDigits(String text) {
        assertTrue(
            IntStream.range(0, text.length()).noneMatch(at -> new LegalIdentifiers(text).holds(at, at + 1)), text
        );
    }

    /*
     * The other texts are more than the memory of the readings holds, so the first one is pushed out of
     * it before the matches found in it are asked about.
     */
    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            Decyzja DKN.5131.17.2024 nakłada karę, a organ ABC jej nie zmienia.|DKN|ABC
            The directive 95/46/EC was repealed, and the ABC agency agreed.|EC|ABC
            """
    )
    void tellsHeldMatchesApartWhateverOtherTextsAreReadMeanwhile(String text, String held, String free) {
        Predicate<MatchResult> holding = new LegalIdentifiers(text).holding();
        IntStream.range(0, 40).forEach(at -> new LegalIdentifiers("Directive 95/46/EC, note " + at).holds(0, 1));
        assertTrue(holding.test(found(text, held)), text);
        assertFalse(holding.test(found(text, free)), text);
    }

    private static MatchResult found(String text, String word) {
        return Pattern.compile(word).matcher(text).results().findFirst().orElseThrow();
    }
}
