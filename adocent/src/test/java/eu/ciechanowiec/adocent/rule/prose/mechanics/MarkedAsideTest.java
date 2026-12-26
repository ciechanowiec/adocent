package eu.ciechanowiec.adocent.rule.prose.mechanics;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.LanguageText;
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
 *
 * <p>A sentence that also holds a link, a monospaced span or a quotation keeps its marked aside, and
 * so does an aside that holds one itself. A marker the author did not write, inside the text of a
 * link, a monospaced span or a quotation, opens no aside, and a relative clause is read only in a
 * sentence without such passages.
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
        List<Finding> found = new LanguageText(this.root, Language.ENGLISH).checked(
            new ParentheticalInformation(), sentence
        );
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
        List<Finding> found = new LanguageText(this.root, Language.POLISH).checked(
            new ParentheticalInformation(), sentence
        );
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
        assertEquals(
            2, new LanguageText(this.root, Language.ENGLISH).checked(new ParentheticalInformation(), sentence).size()
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Umyj ręce (np. przed posiłkiem) i wysusz je (na przykład ręcznikiem).",
            "Przywróć plik (lub kopię zapasową) z nośnika (czyli z dysku)."
        }
    )
    void reportsEachPolishAsideApart(String sentence) {
        assertEquals(
            2, new LanguageText(this.root, Language.POLISH).checked(new ParentheticalInformation(), sentence).size()
        );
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
        assertEquals(
            List.of(), new LanguageText(this.root, Language.ENGLISH).checked(new ParentheticalInformation(), sentence)
        );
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
        assertEquals(
            List.of(), new LanguageText(this.root, Language.POLISH).checked(new ParentheticalInformation(), sentence)
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Bones, https://example.com/vessels[lymph vessels^] and tissue (such as tendons) grow.|(such as tendons)",
            "Run `make` with a target (for example, the tests) first.|(for example, the tests)",
            "The \"`draft`\" stage (also called the outline) takes a week.|(also called the outline)",
            "Keep the token (also known as https://example.com/key[the key^]) safe.|"
                + "(also known as https://example.com/key[the key^])",
            "Run a command (such as `sh`) to build.|(such as `sh`)",
            "Apply for relief (also known as \"`interim relief`\") before the hearing.|"
                + "(also known as \"`interim relief`\")"
        }
    )
    void reportsAnEnglishAsideBesideProtectedText(String sentence, String aside) {
        List<Finding> found = new LanguageText(this.root, Language.ENGLISH).checked(
            new ParentheticalInformation(), sentence
        );
        assertEquals(1, found.size(), sentence);
        assertSpan(found.getFirst(), sentence, aside);
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Kości, https://example.com/naczynia[naczynia chłonne^] i tkanki (np. ścięgna) rosną.|(np. ścięgna)",
            "Uruchom `make` z celem (na przykład z testami) najpierw.|(na przykład z testami)",
            "Etap \"`szkic`\" (inaczej konspekt) trwa tydzień.|(inaczej konspekt)",
            "Przechowuj token (tzw. https://example.com/klucz[klucz^]) bezpiecznie.|"
                + "(tzw. https://example.com/klucz[klucz^])",
            "Uruchom polecenie (np. `sh`), aby zbudować projekt.|(np. `sh`)",
            "Złóż wniosek (tzw. \"`zabezpieczenie`\") przed rozprawą.|(tzw. \"`zabezpieczenie`\")"
        }
    )
    void reportsAPolishAsideBesideProtectedText(String sentence, String aside) {
        List<Finding> found = new LanguageText(this.root, Language.POLISH).checked(
            new ParentheticalInformation(), sentence
        );
        assertEquals(1, found.size(), sentence);
        assertSpan(found.getFirst(), sentence, aside);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Read https://example.com/guide[the guide (for example, its first part)^] before noon.",
            "Set `size (e.g. 10)` in the file.",
            "The form asks \"`Did you (or your family) receive help?`\" twice.",
            "The library (which holds the archive) lends https://example.com/books[the books^].",
            "Read https://example.com/guide[the guide^] (it is short) before noon."
        }
    )
    void leavesEnglishWordingTheAuthorDidNotWriteAlone(String sentence) {
        assertEquals(
            List.of(), new LanguageText(this.root, Language.ENGLISH).checked(new ParentheticalInformation(), sentence)
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Przeczytaj https://example.com/poradnik[poradnik (np. jego pierwszą część)^] przed południem.",
            "Ustaw `size (np. 10)` w pliku.",
            "Ankieta pyta \"`Czy Pan (lub ktoś z rodziny) otrzymał pomoc?`\" dwa razy.",
            "Biblioteka (która przechowuje archiwum) wypożycza https://example.com/ksiazki[książki^].",
            "Przeczytaj https://example.com/poradnik[poradnik^] (jest krótki) przed południem."
        }
    )
    void leavesPolishWordingTheAuthorDidNotWriteAlone(String sentence) {
        assertEquals(
            List.of(), new LanguageText(this.root, Language.POLISH).checked(new ParentheticalInformation(), sentence)
        );
    }

    private static void assertSpan(Finding finding, String sentence, String aside) {
        assertEquals(sentence.indexOf(aside) + 1, finding.span().startColumn(), sentence);
        assertEquals(sentence.indexOf(aside) + aside.length(), finding.span().endColumn(), sentence);
    }
}
