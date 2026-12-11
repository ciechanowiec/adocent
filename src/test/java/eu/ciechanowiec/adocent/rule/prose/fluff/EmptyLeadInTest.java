package eu.ciechanowiec.adocent.rule.prose.fluff;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.LanguageText;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * How the empty lead-in check tells a phrase announcing a statement from the same words doing other
 * work.
 *
 * <p>Each language carries the same scenarios: a lead-in opening a sentence, opening a sentence after
 * another one, after a colon, after a semicolon, after a comma, in italics, in a list item, in
 * lowercase, and a lead-in that is a clause of its own inside a sentence. Accepted sentences hold the same words inside
 * a clause, as a noun, inside a quotation,
 * inside code, as part of a name after a comma, and a longer word that only begins with a listed one.
 * The English it's important to note that and the Polish należy przy tym pamiętać, że are the native
 * cases of each language. The clauses it is worth noting that and należy zaznaczyć, że are reported
 * wherever they stand, while a command with the same verb and a source title holding a clause are not.
 */
class EmptyLeadInTest {

    @TempDir
    private Path root;

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Note that a server can only set its own domain.|Note that",
            "The cookie expires. Notice that the server sets it again.|Notice that",
            "The rule is simple: in other words, every file needs a header.|in other words",
            "The value is stored; basically, it never changes.|basically",
            "The scheduler runs the pods, essentially, without a manual step.|essentially",
            "_Simply put_, you don't control the lifecycle.|Simply put",
            ". Interestingly, the second run is faster.|Interestingly",
            "It's important to note that the museum is closed.|It's important to note that",
            "It should be mentioned that the fee is fixed.|It should be mentioned that",
            "As we will see, the cache fills quickly.|As we will see",
            "At the end of the day, the fee is fixed.|At the end of the day",
            "Basically the fee is fixed.|Basically",
            "Before you pay it is important to note that the fee is fixed.|it is important to note that",
            "It is worth noting that the fee is fixed.|It is worth noting that",
            "The cookie expires. It is noteworthy that the server sets it again.|It is noteworthy that",
            "We should point out that the fee is fixed.|We should point out that",
            "Before you pay we should point out that the fee is fixed.|we should point out that",
            "_It is worth noting that_ the fee is fixed.|It is worth noting that"
        }
    )
    void reportsTheEnglishPhrase(String sentence, String phrase) {
        List<Finding> found = new LanguageText(this.root, Language.ENGLISH).checked(new EmptyLeadIn(), sentence);
        assertEquals(1, found.size(), sentence);
        assertSpan(found.getFirst(), sentence, phrase);
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Warto zauważyć, że serwer ustawia tylko własną domenę.|Warto zauważyć, że",
            "Plik wygasa. Należy podkreślić, że serwer ustawia go ponownie.|Należy podkreślić, że",
            "Reguła jest prosta: innymi słowy, każdy plik ma nagłówek.|innymi słowy",
            "Wartość jest zapisana; zasadniczo, nigdy się nie zmienia.|zasadniczo",
            "Harmonogram uruchamia pody, w istocie, bez ręcznego kroku.|w istocie",
            "_Koniec końców_ opłata jest stała.|Koniec końców",
            ". Jak zobaczymy, druga próba jest szybsza.|Jak zobaczymy",
            "Należy przy tym pamiętać, że muzeum jest zamknięte.|Należy przy tym pamiętać, że",
            "Warto wspomnieć że opłata jest stała.|Warto wspomnieć że",
            "Zasadniczo opłata jest stała.|Zasadniczo",
            "Interpretując wyniki warto pamiętać, że inflacja rośnie wykładniczo.|warto pamiętać, że",
            "Należy zaznaczyć, że opłata jest stała.|Należy zaznaczyć, że",
            "Plik wygasa. Warto wiedzieć, że serwer ustawia go ponownie.|Warto wiedzieć, że",
            "Zauważyć należy, że opłata jest stała.|Zauważyć należy, że",
            "Przy czym zauważyć należy, że opłata jest stała.|zauważyć należy, że",
            "_Należy zaznaczyć że_ opłata jest stała.|Należy zaznaczyć że"
        }
    )
    void reportsThePolishPhrase(String sentence, String phrase) {
        List<Finding> found = new LanguageText(this.root, Language.POLISH).checked(new EmptyLeadIn(), sentence);
        assertEquals(1, found.size(), sentence);
        assertSpan(found.getFirst(), sentence, phrase);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The guard keeps a note that the museum sends.",
            "The two files are essentially identical.",
            "The form is basically complete.",
            "The memo says \"`Note that the museum is closed.`\"",
            "Set `note that` as the label.",
            "The shop sells tea, Simply Put Ltd sells coffee.",
            "Interestingness is not a measure.",
            "The museum is closed on Mondays.",
            "Point out the damaged area to the inspector.",
            "We should point out the damaged area to the inspector.",
            "The guide is worth noting for its maps, and the result is noteworthy.",
            "The memo says \"`It is worth noting that the museum is closed.`\"",
            "Set `We should point out that` as the label.",
            "The sample reads [.lang-pl]#It is noteworthy that# in the old form."
        }
    )
    void leavesOtherEnglishWordingAlone(String sentence) {
        assertEquals(
            List.of(), new LanguageText(this.root, Language.ENGLISH).checked(new EmptyLeadIn(), sentence), sentence
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Muzeum zasadniczo nie zmienia godzin.",
            "Obie wersje są w istocie rzeczy podobne, a plik ma nagłówek.",
            "Warto zauważyć różnicę między plikami.",
            "Notatka mówi \"`Warto zauważyć, że muzeum jest zamknięte`\".",
            "Ustaw `innymi słowy` jako etykietę.",
            "Sklep sprzedaje herbatę, Koniec Końców sp. z o.o. sprzedaje kawę.",
            "Zasadniczość nie jest miarą.",
            "Muzeum jest zamknięte w poniedziałki.",
            "Należy zaznaczyć pole wyboru przed wysłaniem formularza.",
            "Należy zaznaczyć, którą opcję wybrano.",
            "Warto wiedzieć więcej o godzinach otwarcia, a zauważyć należy różnicę między plikami.",
            "Notatka mówi \"`Należy zaznaczyć, że muzeum jest zamknięte`\".",
            "Ustaw `Zauważyć należy, że` jako etykietę.",
            "Próbka brzmi [.lang-en]#Warto wiedzieć, że# w dawnej formie."
        }
    )
    void leavesOtherPolishWordingAlone(String sentence) {
        assertEquals(
            List.of(), new LanguageText(this.root, Language.POLISH).checked(new EmptyLeadIn(), sentence), sentence
        );
    }

    @Test
    void leavesAnEnglishSourceTitleHoldingAClauseAlone() {
        String document = """
            The guide _We should point out that_ lists the rooms.

            == Sources

            . [[guide,Guide]]_Guide_
            [horizontal.source-fields]
            Title:: We should point out that
            Type:: Report
            """;
        assertEquals(List.of(), new LanguageText(this.root, Language.ENGLISH).checked(new EmptyLeadIn(), document));
    }

    @Test
    void leavesAPolishSourceTitleHoldingAClauseAlone() {
        String document = """
            Przewodnik _Warto wiedzieć, że_ wymienia sale.

            == Źródła

            . [[przewodnik,Przewodnik]]_Przewodnik_
            [horizontal.source-fields]
            Tytuł:: Warto wiedzieć, że
            Typ:: Raport
            """;
        assertEquals(List.of(), new LanguageText(this.root, Language.POLISH).checked(new EmptyLeadIn(), document));
    }

    private static void assertSpan(Finding finding, String sentence, String phrase) {
        assertEquals(sentence.indexOf(phrase) + 1, finding.span().startColumn(), sentence);
        assertEquals(sentence.indexOf(phrase) + phrase.length(), finding.span().endColumn(), sentence);
    }
}
