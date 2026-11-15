package eu.ciechanowiec.adocent.rule.polish;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * A Polish heading reads its later words the way a paragraph header does.
 *
 * <p>The dictionary reads {@code Reguły} and {@code Zasady} as surnames as well as ordinary nouns, so
 * a name reading alone keeps no capital. A word known only as a name and a spelling the document's
 * prose capitalizes by choice keep theirs. Another form of such a name keeps its capital too, and so
 * does the first word after a question mark or an exclamation mark inside the heading, and the word
 * opening a quoted name. A number typed before the title is not its first word.
 */
class HeadingSentenceCaseTest {

    private static final String BODY = "\n\nSerwer zapisuje plik.";

    private static final char LOW_QUOTE = 0x201E;

    private static final char RIGHT_QUOTE = 0x201D;

    private static final HeadingSentenceCase CASING = new HeadingSentenceCase(new Vocabulary(Set.of()));

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Wyjątki od Reguły|Klient opłaca fakturę.|1",
            "Płatności i Zasady|Klient opłaca fakturę.|1",
            "Zasady Płatności|Klient opłaca fakturę.|1",
            "Wyjątki od reguły|Klient opłaca fakturę.|0",
            "Podróż do Londynu|Klient opłaca fakturę.|0",
            "Biuro w Warszawie|Klient opłaca fakturę.|1",
            "Biuro w Warszawie|Oddział w Warszawie działa od rana.|0"
        }
    )
    void readsLaterWordsAgainstTheDictionaryAndTheProse(
        String heading, String prose, int expected, @TempDir Path root
    ) {
        assertEquals(expected, raised(root, prose + "\n\n== " + heading + BODY).size());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Wulkany poza Ziemią|Sonda okrąża Ziemię co dobę.|0",
            "Wulkany poza Ziemią|Sonda krąży wokół Ziemi co dobę.|0",
            "Wulkany poza Ziemią|Klient opłaca fakturę.|1",
            "Wulkany poza Ziemią|Ziemia krąży wokół Słońca.|1",
            "Wulkany poza Ziemią|Sonda mija Ziel co dobę.|1",
            "Wulkany Poza Ziemią|Sonda okrąża Ziemię co dobę.|1",
            "Wulkany poza Ziemią i Księżycem|Sonda okrąża Ziemię co dobę.|1"
        }
    )
    void keepsAnotherFormOfANameTheProseCapitalizes(String heading, String prose, int expected, @TempDir Path root) {
        assertEquals(expected, raised(root, prose + "\n\n== " + heading + BODY).size());
    }

    /*
     * A name of several words keeps its capitals in another form when each of its words has the base
     * form of the prose's word at the same place, so a part of the name alone or a word of another
     * name is still judged.
     */
    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Ocena Sądu Okręgowego|Apelację rozpoznał Sąd Okręgowy.|0",
            "Ocena Sądu Okręgowego|Wyrok wydał Sąd Okręgowy w Gliwicach.|0",
            "Stanowisko Sądu Okręgowego|Pismo trafiło do Sądu Okręgowego.|0",
            "Ocena Sądu Rejonowego|Apelację rozpoznał Sąd Okręgowy.|1",
            "Ocena Sądu Okręgowego|Apelację rozpoznał sąd okręgowy.|1",
            "Ocena Okręgowego Sądu|Apelację rozpoznał Sąd Okręgowy.|1",
            "Ocena Sądu Okręgowego|Sąd Okręgowy zmienił wyrok.|1",
            "Ocena Sądu Okręgowego|Według Sądu Okręgowego wyrok jest błędny.|0",
            "Ocena Sądu Okręgowego|Dlatego Sąd Okręgowy zmienił wyrok.|1",
            "Orzecznictwo Trybunału Konstytucyjnego|Wyrok wydał. Trybunał Konstytucyjny (TK) orzekł.|0",
            "Orzecznictwo Trybunału Konstytucyjnego|Wyrok wydał. Trybunał Konstytucyjny orzekł.|1",
            "Orzecznictwo Trybunału Konstytucyjnego|Wyrok wydał. Trybunał Konstytucyjny (TS) orzekł.|1",
            "Opinia Zarządu Transportu Miejskiego|Pismo dotarło do Dyrektora Zarządu Transportu Miejskiego (ZTM).|0",
            "Opinia Zarządu Transportu Miejskiego|Dyrektor Zarządu Transportu Miejskiego w Gdańsku (ZTM) pisze.|0",
            "Opinia Zarządu Transportu Miejskiego|Pismo trafiło do Dyrektora Zarządu Transportu Miejskiego.|1",
            "Opinia Transportu Miejskiego|Pismo trafiło do Dyrektora Zarządu Transportu Miejskiego (ZTM).|1"
        }
    )
    void keepsAnotherFormOfANameOfSeveralWords(String heading, String prose, int expected, @TempDir Path root) {
        assertEquals(expected, raised(root, prose + "\n\n== " + heading + BODY).size(), heading);
    }

    /*
     * A link to a defined name shows that name in the case the author chose for it, so its label
     * vouches for a capital in the middle of a sentence. A label opening its sentence and a label of
     * a link to a section vouch for nothing.
     */
    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Klient przestrzega xref:#regulamin[Regulaminu].|0",
            "Klient zna treść xref:#regulamin[Regulaminu] i ją akceptuje.|0",
            "Klient zna treść <<regulamin,Regulaminu>>.|0",
            "xref:#regulamin[Regulamin] obowiązuje od dziś.|1",
            "Klient przestrzega xref:#regulamin[regulaminu].|1",
            "Klient przestrzega xref:#zasady[Regulaminu].|1"
        }
    )
    void keepsTheCapitalOfADefinedNameItsLinksShow(String use, int expected, @TempDir Path root) {
        String body = "[[regulamin]]_Regulamin_ to ten dokument.\n\n" + use + "\n\n== Zakres Regulaminu"
            + BODY + "\n\n[[zasady]]\n== Zasady sprzedaży" + BODY;
        assertEquals(expected, raised(root, body).size(), use);
    }

    /*
     * The legal reference rule requires the capital of an established act name after a statutory
     * unit, so this rule leaves that word alone. The same name outside a reference is still judged.
     */
    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Art. 30 Konstytucji a wolność słowa|0",
            "Wolność słowa w art. 54 Konstytucji|0",
            "Art. 32 ust. 1 i 2 Konstytucji w orzecznictwie|0",
            "Art. 6 RODO w praktyce|0",
            "Wykładnia Konstytucji|1",
            "Art. 30 Konstytucji a Wolność słowa|1",
            "Art. 30 ustawy a Wolność słowa|1"
        }
    )
    void leavesAnEstablishedActNameAfterAReferenceToTheReferenceRule(
        String heading, int expected, @TempDir Path root
    ) {
        assertEquals(expected, raised(root, "Klient opłaca fakturę.\n\n== " + heading + BODY).size(), heading);
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Pomiary w zlewni potoku Wilczego|Wilczy|0",
            "Pomiary w zlewni potoku Wilczego|Wilczego|0",
            "Pomiary w zlewni potoku Wilczego|wilczy|1",
            "Pomiary w zlewni potoku Wilczego|Wil|1",
            "Pomiary w zlewni potoku Wilczego|Dolny Wilczy|1",
            "Pomiary w Zlewni potoku Wilczego|Wilczy|1"
        }
    )
    void keepsAnotherFormOfANameTheVocabularyDeclares(
        String heading, String declared, int expected, @TempDir Path root
    ) {
        HeadingSentenceCase casing = new HeadingSentenceCase(new Vocabulary(Set.of(declared)));
        assertEquals(expected, raised(casing, root, "== " + heading + BODY).size());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Ile dawek trzeba podać? Kto płaci za szczepienie|0",
            "Termin mija w piątek! Kto płaci za szczepienie|0",
            "Czy szczepienie boli? Ile dawek trzeba podać? Kto płaci|0",
            "Ile dawek trzeba podać? \"Kto płaci\" za szczepienie|0",
            "Ile dawek trzeba podać? kto płaci za szczepienie|0",
            "Ile dawek trzeba podać? Kto Płaci za szczepienie|1",
            "Ile dawek trzeba podać. Kto płaci za szczepienie|1",
            "Ile dawek trzeba podać, Kto płaci za szczepienie|1",
            "Ile Dawek trzeba podać? Kto płaci za szczepienie|1"
        }
    )
    void opensEachQuestionOrExclamationWithACapital(String heading, int expected, @TempDir Path root) {
        assertEquals(expected, raised(root, "== " + heading + BODY).size());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "1. Uzyskanie tokena dostępowego|0",
            "2.1. Uwierzytelnianie tokenem|0",
            "2.1 Uwierzytelnianie tokenem|0",
            "18. urodziny klienta|0",
            "1. Uzyskanie Tokena Dostępowego|1",
            "2.1. Uwierzytelnianie Tokenem|1",
            "5 Kroków do wdrożenia|1",
            "§ 1. Postanowienia ogólne|0",
            "§ 2 Postępowanie z informacjami poufnymi|0",
            "§ 12. Postanowienia Końcowe|1",
            "§ 2 Postępowanie z Informacjami poufnymi|1"
        }
    )
    void readsTheWordAfterATypedNumberAsTheFirstWord(String heading, int expected, @TempDir Path root) {
        assertEquals(expected, raised(root, "== " + heading + BODY).size());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Kto może skorzystać z programu \"Rodzina na swoim\"|0",
            "Kto może skorzystać z programu \"`Rodzina na swoim`\"|0",
            "Kto może skorzystać z programu \"rodzina na swoim\"|0",
            "Kto może skorzystać z programu \"Rodzina Na Swoim\"|1",
            "Kto Może skorzystać z programu \"Rodzina na swoim\"|1",
            "Kto może skorzystać z programu Rodzina na swoim|1"
        }
    )
    void keepsTheCapitalOpeningAQuotedName(String heading, int expected, @TempDir Path root) {
        assertEquals(expected, raised(root, "== " + heading + BODY).size());
    }

    @Test
    void keepsTheCapitalOpeningANameInTypographicQuotes(@TempDir Path root) {
        String heading = "Kto może skorzystać z programu %sRodzina na swoim%s".formatted(LOW_QUOTE, RIGHT_QUOTE);
        assertEquals(0, raised(root, "== " + heading + BODY).size());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Zasady Płatności|0|1", "Zasady Płatności|-1|1", "Zasady Płatności|1|1",
            "Zasady płatności|0|0", "Zasady Płatności|2|0", "Zasady Płatności|-2|0"
        }
    )
    void readsATitleWrittenOverAnUnderlineAsAHeading(String heading, int longer, int expected, @TempDir Path root) {
        String underline = "-".repeat(heading.length() + longer);
        assertEquals(expected, raised(root, heading + "\n" + underline + BODY).size(), heading + " " + longer);
    }

    private static List<Finding> raised(Path root, String body) {
        return raised(CASING, root, body);
    }

    @SneakyThrows
    private static List<Finding> raised(HeadingSentenceCase casing, Path root, String body) {
        Path file = root.resolve("dokument.adoc");
        Files.writeString(file, "= Tytuł dokumentu\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        return casing.findings(new DocumentParse(repository, repository.required(file), Language.POLISH).parsed());
    }
}
