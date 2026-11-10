package eu.ciechanowiec.adocent.rule.terminology;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.LanguageText;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * How a term form check reads wording inside AsciiDoc single quotation marks in English and Polish.
 *
 * <p>Such wording, as the official title of a regulation, keeps the case of its source and isn't
 * compared. An apostrophe, or a quotation that ends before a term, leaves that term compared. Each
 * language has the same three reported and three accepted scenarios.
 */
class TermQuotationTest {

    private static final TermForm RULE = new TermForm(new Vocabulary(Set.of()));

    private static final String ORDER_FORM = "Order Form";

    private static final String ZAMOWIENIE = "Formularz Zamówienia";

    @TempDir
    private Path root;

    static Stream<Arguments> englishQuotation() {
        return Stream.of(
            Arguments.of(
                "The '`old`' Order Form is attached. Customers fill in the order form online.", List.of(ORDER_FORM)
            ),
            Arguments.of(
                "The dealers`' Order Form is attached. Customers fill in the order form online.", List.of(ORDER_FORM)
            ),
            Arguments.of(
                "The cover reads '`Return it`', and the Order Form is attached. Customers fill in the order form.",
                List.of(ORDER_FORM)
            )
        );
    }

    static Stream<String> englishQuotationAccepted() {
        return Stream.of(
            "The accessibility regulations apply. Their full name is"
                + " '`The Public Sector Bodies (No. 2) Accessibility Regulations 2018`'.",
            "The order form is attached. Its cover reads '`Order Form`'.",
            "Customers fill in the order form. The dealers`' guide quotes '`The Order Form Rules 2020`' in full."
        );
    }

    static Stream<Arguments> polishQuotation() {
        return Stream.of(
            Arguments.of(
                "Zespół wysłał '`stary`' Formularz Zamówienia. Klienci wypełniają formularz zamówienia w sieci.",
                List.of(ZAMOWIENIE)
            ),
            Arguments.of(
                "Panel Cloudflare`'a i Formularz Zamówienia są gotowe. Klienci wypełniają formularz zamówienia.",
                List.of(ZAMOWIENIE)
            ),
            Arguments.of(
                "Okładka mówi '`Zwróć go`', a Formularz Zamówienia jest w załączniku. Klienci wypełniają formularz"
                    + " zamówienia.",
                List.of(ZAMOWIENIE)
            )
        );
    }

    static Stream<String> polishQuotationAccepted() {
        return Stream.of(
            "Gmina spełnia wymagania dostępności. Pełny tytuł rozporządzenia brzmi"
                + " '`Rozporządzenie o Podmiotach Publicznych (Nr 2) Wymagania Dostępności 2018`'.",
            "Formularz zamówienia jest w załączniku. Okładka mówi '`Formularz Zamówienia`'.",
            "Klienci wypełniają formularz zamówienia. Poradnik Cloudflare`'a cytuje '`Zasady Formularza Zamówienia"
                + " 2020`' w całości."
        );
    }

    @ParameterizedTest
    @MethodSource("englishQuotation")
    void comparesAnEnglishTermOutsideAQuotation(String body, List<String> reported) {
        assertEquals(reported, reported(new LanguageText(this.root, Language.ENGLISH).checked(RULE, body)), body);
    }

    @ParameterizedTest
    @MethodSource("englishQuotationAccepted")
    void leavesAnEnglishQuotationUncompared(String body) {
        assertEquals(List.of(), new LanguageText(this.root, Language.ENGLISH).checked(RULE, body), body);
    }

    @ParameterizedTest
    @MethodSource("polishQuotation")
    void comparesAPolishTermOutsideAQuotation(String body, List<String> reported) {
        assertEquals(reported, reported(new LanguageText(this.root, Language.POLISH).checked(RULE, body)), body);
    }

    @ParameterizedTest
    @MethodSource("polishQuotationAccepted")
    void leavesAPolishQuotationUncompared(String body) {
        assertEquals(List.of(), new LanguageText(this.root, Language.POLISH).checked(RULE, body), body);
    }

    private static List<String> reported(List<Finding> findings) {
        return findings.stream()
            .map(Finding::message)
            .map(message -> message.substring(1, message.indexOf("' conflicts")))
            .toList();
    }
}
