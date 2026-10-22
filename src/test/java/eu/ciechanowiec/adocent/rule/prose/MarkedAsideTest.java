package eu.ciechanowiec.adocent.rule.prose;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.rule.EnglishText;
import eu.ciechanowiec.adocent.rule.PolishText;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * How the parenthetical check reads an aside that opens with a marker.
 *
 * <p>Each language carries the same scenarios: examples, a restatement, another name and an
 * alternative open the aside, a nested parenthesis stays inside it, and two asides in one sentence
 * are reported apart. Accepted sentences hold a unit conversion, a range, an acronym, a marker later
 * in the parentheses, a word that only begins with a marker, a function application, or a marked
 * aside the sentence never closes. A Polish "w tym" before a singular locative means "in this"
 * rather than "including" and opens no aside.
 */
class MarkedAsideTest {

    @TempDir
    private Path root;

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Dry your hands with a towel (e.g., a paper towel).|(e.g., a paper towel)",
            "Send the form (i.e., the signed copy) to the office.|(i.e., the signed copy)",
            "Each request (for example, a file upload) passes through the gateway.|(for example, a file upload)",
            "Some requests (for instance, uploads) take longer.|(for instance, uploads)",
            "The report lists the costs (such as rent and wages) for each year.|(such as rent and wages)",
            "The clinic treats seasonal allergy (also called hay fever) in spring.|(also called hay fever)",
            "A cookie (also known as a web cookie) stores the session.|(also known as a web cookie)",
            "Restore the file from the archive (or the backup) before noon.|(or the backup)",
            "The first stage (called the draft) takes a week.|(called the draft)",
            "Every cost (including travel) needs a receipt.|(including travel)",
            "All participants (including children) receive tickets.|(including children)",
            "Some requests (For example, uploads) take longer.|(For example, uploads)",
            "The report lists the costs (such as wages (paid monthly)) for each year.|"
                + "(such as wages (paid monthly))"
        }
    )
    void reportsTheWholeEnglishAside(String sentence, String aside) {
        List<Finding> found = new EnglishText(this.root).checked(new ParentheticalInformation(), sentence);
        assertEquals(1, found.size(), sentence);
        assertSpan(found.getFirst(), sentence, aside);
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Wysusz ręce ręcznikiem (np. papierowym).|(np. papierowym)",
            "Wyślij formularz (tj. podpisaną kopię) do biura.|(tj. podpisaną kopię)",
            "Każde żądanie (na przykład przesłanie pliku) przechodzi przez bramę.|(na przykład przesłanie pliku)",
            "Niektóre żądania (m.in. przesłanie pliku) trwają dłużej.|(m.in. przesłanie pliku)",
            "Raport wymienia koszty (czyli czynsz i płace) za każdy rok.|(czyli czynsz i płace)",
            "Klinika leczy katar sienny (inaczej pyłkowicę) wiosną.|(inaczej pyłkowicę)",
            "Plik cookie (tzw. ciasteczko) przechowuje sesję.|(tzw. ciasteczko)",
            "Przywróć plik z archiwum (lub z kopii zapasowej) przed południem.|(lub z kopii zapasowej)",
            "Pierwszy etap (zwany szkicem) trwa tydzień.|(zwany szkicem)",
            "Każdy koszt (w tym podróż) wymaga rachunku.|(w tym podróż)",
            "Wszyscy uczestnicy (w tym dzieci) otrzymują bilety.|(w tym dzieci)",
            "Niektóre żądania (Na przykład przesłanie pliku) trwają dłużej.|(Na przykład przesłanie pliku)",
            "Raport wymienia koszty (m.in. płace (wypłacane co miesiąc)) za każdy rok.|"
                + "(m.in. płace (wypłacane co miesiąc))"
        }
    )
    void reportsTheWholePolishAside(String sentence, String aside) {
        List<Finding> found = new PolishText(this.root).checked(new ParentheticalInformation(), sentence);
        assertEquals(1, found.size(), sentence);
        assertSpan(found.getFirst(), sentence, aside);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Wash your hands (e.g., before meals) and dry them (for example, with a towel).",
            "Restore the file (or the backup) from a medium (such as a disk)."
        }
    )
    void reportsEachEnglishAsideApart(String sentence) {
        assertEquals(2, new EnglishText(this.root).checked(new ParentheticalInformation(), sentence).size());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Umyj ręce (np. przed posiłkiem) i wysusz je (na przykład ręcznikiem).",
            "Przywróć plik (lub kopię zapasową) z nośnika (czyli z dysku)."
        }
    )
    void reportsEachPolishAsideApart(String sentence) {
        assertEquals(2, new PolishText(this.root).checked(new ParentheticalInformation(), sentence).size());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The layer lies at about 35 kilometres (115,000 ft) altitude.",
            "The survey ran for three years (2019-2021).",
            "The central processing unit (CPU) runs the program.",
            "Dry your hands with a towel (a paper towel, for example).",
            "Fill in the order (ordering form) before noon.",
            "The value (calledValue) is stored.",
            "The function g(or x) returns a number.",
            "Dry your hands with a towel.",
            "Dry your hands with a towel (e.g., a paper towel."
        }
    )
    void leavesOtherEnglishParenthesesAlone(String sentence) {
        assertEquals(List.of(), new EnglishText(this.root).checked(new ParentheticalInformation(), sentence));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Warstwa leży na wysokości około 35 kilometrów (115 000 stóp).",
            "Badanie trwało trzy lata (2019-2021).",
            "Produkt krajowy brutto (PKB) wzrósł o 2%.",
            "Wysusz ręce ręcznikiem (papierowym, na przykład).",
            "Kontener (ang. container) izoluje proces.",
            "Czy zrobiłeś (-aś) kopię zapasową?",
            "Wypełnij zamówienie (lubelskie biuro) przed południem.",
            "Funkcja g(lub x) zwraca liczbę.",
            "Program zapisuje kopię (w tym samym katalogu) co godzinę.",
            "Kompilator ustala rozmiar tablicy (w tym przypadku pięć elementów).",
            "Wysusz ręce ręcznikiem.",
            "Wysusz ręce ręcznikiem (np. papierowym."
        }
    )
    void leavesOtherPolishParenthesesAlone(String sentence) {
        assertEquals(List.of(), new PolishText(this.root).checked(new ParentheticalInformation(), sentence));
    }

    private static void assertSpan(Finding finding, String sentence, String aside) {
        assertEquals(sentence.indexOf(aside) + 1, finding.span().startColumn(), sentence);
        assertEquals(sentence.indexOf(aside) + aside.length(), finding.span().endColumn(), sentence);
    }
}
