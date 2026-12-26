package eu.ciechanowiec.adocent.rule.convention;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.LanguageText;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * How the currency, range and optional ending conventions read a Polish document.
 *
 * <p>Each rule is shown objecting to the Polish forms it reads and leaving alone the correct Polish
 * that shares their spelling, such as {@code od} saying since when, the gender marker in
 * {@code Pan(i)} and the adjective {@code dolarowy}.
 *
 * <p>The unit convention objects to the same units written hard against a number as in English, and
 * leaves alone the Polish ways of naming a decade or a century, which put no letter after the digits.
 */
class PolishConventionTest {

    private static final char NO_BREAK = 0xA0;

    @TempDir
    private Path root;

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Opłata wynosi 40 zł PLN.", "Opłata wynosi 40 zł złotych.", "Opłata wynosi PLN 40 zł.",
            "Opłata wynosi 1 250 zł PLN.", "Opłata wynosi 40,50 zł PLN.", "Opłata wynosi $40 dolarów.",
            "Opłata wynosi 40 $ USD.", "Opłata wynosi $5 dolara.", "Czynsz wynosi 4 200 zł złotych.",
            "Dotacja wynosi 1 250 000 zł PLN.", "Czynsz wynosi 4" + NO_BREAK + "200 zł złotych."
        }
    )
    void objectsToASymbolAndANameInOneAmount(String text) {
        List<Finding> found = new LanguageText(this.root, Language.POLISH).checked(new Currency(), text);
        assertEquals(1, found.size(), text);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Opłata wynosi 40 zł.", "Opłata wynosi 40 złotych.", "Opłata wynosi 40 PLN.",
            "Opłata wynosi $40.", "Kurs dolarowy spadł do 4 zł.", "Konto dolarowe ma saldo 40 USD.",
            "Czynsz wynosi 4 200 zł miesięcznie.", "Czynsz wynosi 4 200 zł.", "Czynsz wynosi 4 200 złotych.",
            "Czynsz wynosi 4 200 zł, płatne w złotych."
        }
    )
    void acceptsAnAmountWithOneCurrencyMark(String text) {
        assertEquals(List.of(), new LanguageText(this.root, Language.POLISH).checked(new Currency(), text), text);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Wybierz wartość między 5-10.", "Limit wynosi pomiędzy 5 - 10 zapytań."})
    void objectsToARangeIntroducedByAWord(String text) {
        assertEquals(1, new LanguageText(this.root, Language.POLISH).checked(new Ranges(), text).size(), text);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Wybierz wartość 5-10.", "Pracuję tu od 2-3 lat.", "Kod 5-10 oznacza błąd.",
            "Wybierz wartość między 5 a 10.", "Termin mija między 2028-08-01 a 2028-08-31.",
            "Przywracanie trwa od jednej do trzech godzin.", "Pomiary trwały od czerwca do sierpnia 2028 roku."
        }
    )
    void acceptsARangeTheDashAloneCarries(String text) {
        assertEquals(List.of(), new LanguageText(this.root, Language.POLISH).checked(new Ranges(), text), text);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Skopiuj plik(i) do katalogu.", "Lista użytkownik(ów) jest pusta.", "Zapisz raport(y) na dysku."
        }
    )
    void objectsToAPluralEndingInParentheses(String text) {
        assertEquals(1, new LanguageText(this.root, Language.POLISH).checked(new OptionalPlurals(), text).size(), text);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Szanowny Pan(i) otrzyma odpowiedź.", "Wartość max(i) jest liczbą.", "Funkcja f(i) zwraca liczbę.",
            "Zrobił(a) to wczoraj.", "Był(e)ś tam wczoraj.", "Skopiuj pliki do katalogu."
        }
    )
    void acceptsParenthesesThatMarkNoPlural(String text) {
        assertEquals(
            List.of(), new LanguageText(this.root, Language.POLISH).checked(new OptionalPlurals(), text), text
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Jeśli pracowałeś(-aś) za granicą, dołącz zaświadczenie.", "Lista kontenera(-ów) jest pusta.",
            "Zapisz plik(-i) na dysku.", "Czy wybrałeś(-łaś) już termin?"
        }
    )
    void objectsToAnAlternativeEndingInParentheses(String text) {
        List<Finding> found = new LanguageText(this.root, Language.POLISH).checked(new OptionalPlurals(), text);
        assertEquals(1, found.size(), text);
        String word = text.substring(0, text.indexOf(')') + 1);
        assertEquals(
            "'%s' podaje alternatywną końcówkę w nawiasie".formatted(word.substring(word.lastIndexOf(' ') + 1)),
            found.getFirst().message()
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Lista kontenerów jest pusta.", "Lista kontenera (zob. niżej) jest pusta.",
            "Lista kontenera (-ów) jest pusta.", "Wartość x(-1) jest ujemna."
        }
    )
    void acceptsAParenthesisThatHoldsNoAlternativeEnding(String text) {
        assertEquals(
            List.of(), new LanguageText(this.root, Language.POLISH).checked(new OptionalPlurals(), text), text
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Żądanie wygasa po 5s.", "Archiwum ma rozmiar 512MB po kompresji.",
            "Odpytywanie trwa 250ms, potem się kończy.", "Dzierżawa trwa 30min.", "Zadanie ponawia próbę po 12h.",
            "Token wygasa po 21s.", "Limit czasu wynosi 3600s.", "Odczekaj 10s przed ponowieniem.",
            "Przechowuj logi przez 7d (tydzień)."
        }
    )
    void objectsToAUnitAgainstItsNumber(String text) {
        List<Finding> found = new LanguageText(this.root, Language.POLISH).checked(new Units(), text);
        assertEquals(1, found.size(), text);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Ozon ubywa od końca lat 70.", "Odbudowa nastąpi w XXI wieku.", "Odbudowa nastąpi w 21. wieku.",
            "Druga próba z 2. serii się powiodła.", "Młyny powstawały w XIX wieku i w roku 2000.",
            "Żądanie wygasa po 5{nbsp}s.", "Żądanie wygasa po 21 s.", "Odczekaj najpierw 5minut."
        }
    )
    void acceptsANumberWithoutAUnitAgainstIt(String text) {
        assertEquals(List.of(), new LanguageText(this.root, Language.POLISH).checked(new Units(), text), text);
    }
}
