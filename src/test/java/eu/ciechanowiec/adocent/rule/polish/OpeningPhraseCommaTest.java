package eu.ciechanowiec.adocent.rule.polish;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.LanguageText;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * How a comma after a Polish opening phrase is read.
 *
 * <p>A phrase such as W przypadku or Dzięki opens a sentence without a verb of its own and takes no
 * comma. The same words also end in a clause, an inserted clause or an apposition, and a list may
 * follow them, and then the comma belongs there. A word the dictionary gives no reading could be a
 * verb, so it leaves the comma unreported.
 */
class OpeningPhraseCommaTest {

    private static final int COMMA_COLUMN = 25;

    @ParameterizedTest
    @ValueSource(
        strings = {
            "W przypadku płatności elektronicznych, wydrukuj dowód opłaty.",
            "Dzięki temu rozwiązaniu, klienci szybciej otrzymują odpowiedź.",
            "W zależności od regionu, obowiązują inne terminy.",
            "Ze względu na duże obciążenie serwera, odpowiedź przychodzi później.",
            "Z uwagi na bezpieczeństwo danych, zmień hasło.",
            "W razie awarii zasilania, uruchom generator.",
            "Na podstawie zebranych danych, przygotowaliśmy raport.",
            "Na podstawie danych z 2024 roku, przygotowaliśmy raport.",
            "W przypadku braku odpowiedzi, zadzwoń do działu obsługi.",
            "w przypadku płatności kartą, zachowaj potwierdzenie.",
            "W przypadku płatności elektronicznych, wydrukuj i zabierz ze sobą dowód opłaty.",
            "W przypadku pytań dotyczących umowy,\nnapisz do działu obsługi.",
            "W przypadku pytań lub uwag, napisz do działu obsługi.",
            "W przypadku ataków tego typu, fałszywa witryna lub wiadomość wygląda wiarygodnie.",
            "Klient zapłacił. W przypadku zwrotu, bank oddaje pieniądze w ciągu tygodnia."
        }
    )
    void reportsTheCommaAfterAnOpeningPhraseWithoutAVerb(String body, @TempDir Path root) {
        assertEquals(1, findings(root, body).size(), body);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "W przypadku płatności elektronicznych wydrukuj dowód opłaty.",
            "W przypadku, gdy płatność się nie powiedzie, powtórz ją.",
            "W przypadku, w którym klient zrezygnuje, zwracamy opłatę.",
            "Dzięki temu, że serwer działa szybciej, klienci czekają krócej.",
            "Ze względu na wprowadzoną reformę, która obniżyła podatki, dochody spadły.",
            "W zależności od tego, czy klient ma konto, proces wygląda inaczej.",
            "W zależności od tego, ile osób przyjdzie, zamówimy salę.",
            "Z uwagi na to, iż termin minął, wniosek odrzucono.",
            "W przypadku klientów, w których imieniu działa pełnomocnik, wymagamy pełnomocnictwa.",
            "Na podstawie umowy, którą podpisano w maju, firma wypłaca premie.",
            "W przypadku błędu, co zdarza się rzadko, aplikacja się zamyka.",
            "W przypadku spółek, czyli podmiotów prawa handlowego, obowiązuje inny termin.",
            "Dzięki Janowi Kowalskiemu, prezesowi fundacji, projekt powstał.",
            "W przypadku pytań, uwag lub wątpliwości prosimy o kontakt.",
            "Dzięki szybkim serwerom, sprawnym sieciom i dobrym procedurom usługa działa stabilnie.",
            "W razie awarii (np. braku zasilania, przepięcia) uruchom generator."
        }
    )
    void keepsTheCommaThatOpensAClauseAnInsertionOrAList(String body, @TempDir Path root) {
        assertEquals(List.of(), findings(root, body), body);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "W przypadku gdy płatność się nie powiedzie, powtórz ją.",
            "W przypadku jeśli płatność się nie powiedzie, powtórz ją.",
            "Dzięki temu że serwer działa szybciej, klienci czekają krócej.",
            "W razie potrzeby można, a nawet trzeba, zmienić ustawienia.",
            "Dzięki temu rozwiązaniu jest szybciej, a klienci są zadowoleni.",
            "W przypadku awarii mając kopię, odtwórz dane.",
            "W przypadku awarii serwerowni Zgrzbluk, uruchom zapasowy serwer.",
            "Klienci, w przypadku płatności elektronicznych, drukują dowód.",
            "Według regulaminu, klienci płacą z góry."
        }
    )
    void leavesASentenceWhoseOpeningIsNotAVerblessListedPhrase(String body, @TempDir Path root) {
        assertEquals(List.of(), findings(root, body), body);
    }

    @Test
    void marksTheCommaItself(@TempDir Path root) {
        List<Finding> found = findings(root, "W razie awarii zasilania, uruchom generator.");
        assertEquals(1, found.size());
        assertEquals(COMMA_COLUMN, found.getFirst().span().startColumn());
        assertEquals(COMMA_COLUMN, found.getFirst().span().endColumn());
    }

    private static List<Finding> findings(Path root, String body) {
        return new LanguageText(root, Language.POLISH).checked(new OpeningPhraseComma(), body);
    }
}
