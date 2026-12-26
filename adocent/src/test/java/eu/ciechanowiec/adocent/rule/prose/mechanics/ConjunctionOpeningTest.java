package eu.ciechanowiec.adocent.rule.prose.mechanics;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.ProseSentenceMessage;
import eu.ciechanowiec.adocent.rule.LanguageText;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * How the conjunction opening check tells a paragraph joined to the one before it from a paragraph
 * that stands on its own.
 *
 * <p>Each language carries the same scenarios. Reported paragraphs open with each listed word, after
 * another paragraph and as the first paragraph of the document, followed by a comma, in italics, as
 * a numbered paragraph, as a paragraph attached by a list continuation, as an unordered list item, as
 * an admonition, and inside an example block. Accepted paragraphs hold the word inside the paragraph,
 * in lowercase as a genuine-list item, in a table cell, inside a quotation, after a parenthesis, in a
 * block title, a verse, a quote block and a listing, a longer word that only begins with a listed
 * one, and a paragraph whose first line holds no letter. The English so far, so many, so much, so
 * long as, because, so-called and nor'easter, and the Polish initial A., the numeral I., the label
 * A), the size A4 and the clauses opening with aby, żeby and ponieważ are the native cases of each language. A word
 * listed for the other language is not
 * read, so the English article A and the pronoun I stay unreported.
 *
 * <p>Every reported opening carries the message that the paragraph is tied to the one before it,
 * except an English so that or so as to, which states a purpose and carries the purpose message over
 * the whole phrase, after another paragraph and as the first paragraph, in italics, in capitals, as a
 * numbered paragraph and before a pronoun subject. The English so that's, so that is, so that isn't, so that
 * won't, so that cannot and so that leaves open with the demonstrative that, and so thatched with a longer word, so
 * each is reported as
 * the conjunction so. The Polish więc keeps the tie message also before a purpose clause, as in więc
 * żeby or więc, aby, and before the demonstrative to. A purpose clause written after the main clause
 * stays unreported in both languages.
 */
class ConjunctionOpeningTest {

    private static final String BUT = "But";

    private static final String ALE = "Ale";

    private static final String SO = "So";

    @TempDir
    private Path root;

    @ParameterizedTest
    @MethodSource("englishOpenings")
    void reportsTheEnglishOpening(String body, int line, int column, String word) {
        List<Finding> found = new LanguageText(this.root, Language.ENGLISH).checked(new ConjunctionOpening(), body);
        assertEquals(1, found.size(), body);
        assertPlace(found.getFirst(), line, column, word);
        assertEquals(
            message(ProseSentenceMessage.CONJUNCTION_OPENING, Language.ENGLISH, word), found.getFirst().message()
        );
    }

    @ParameterizedTest
    @MethodSource("englishPurposes")
    void namesThePurposeOfAnEnglishOpening(String body, int line, int column, String phrase) {
        List<Finding> found = new LanguageText(this.root, Language.ENGLISH).checked(new ConjunctionOpening(), body);
        assertEquals(1, found.size(), body);
        assertPlace(found.getFirst(), line, column, phrase);
        assertEquals(
            message(ProseSentenceMessage.CONJUNCTION_PURPOSE, Language.ENGLISH, phrase), found.getFirst().message()
        );
    }

    @ParameterizedTest
    @MethodSource("polishOpenings")
    void reportsThePolishOpening(String body, int line, int column, String word) {
        List<Finding> found = new LanguageText(this.root, Language.POLISH).checked(new ConjunctionOpening(), body);
        assertEquals(1, found.size(), body);
        assertPlace(found.getFirst(), line, column, word);
        assertEquals(
            message(ProseSentenceMessage.CONJUNCTION_OPENING, Language.POLISH, word), found.getFirst().message()
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The hall is free. But the kitchen is booked.",
            "The kit holds:\n\n. a torch,\n. or a lamp.",
            "|===\n|Option |Note\n\n|Card\n|But only above EUR 10\n|===",
            "The guard says:\n\n\"`But the museum is closed.`\"",
            "The fee covers the hall.\n\n(But the kitchen costs extra.)",
            ".But a block title\nThe hall seats 80 people.",
            "[verse]\n____\nBut the night was long.\n____",
            "[quote]\n____\nBut the museum is closed.\n____",
            "----\nBut the museum is closed.\n----",
            "Android phones need the app.\n\nOrders close at 17:00.",
            "So far, the hall has 80 seats.",
            "So many guests came that the hall filled.",
            "So much depends on the weather.",
            "So long as the fee is paid, the hall stays booked.",
            "Because the hall is booked, the meeting moves to Room 4.",
            "So-called hybrid meetings need a screen.",
            "Nor'easters close the harbor in winter.",
            "The list names every record so that readers can check the source.",
            "To let readers check the source, the list names every record.",
            "A deposit is money paid at the start.\n\nI signed the form.",
            "The hall opens daily.\n\n10:00 - 22:00"
        }
    )
    void leavesOtherEnglishParagraphsAlone(String body) {
        assertEquals(
            List.of(), new LanguageText(this.root, Language.ENGLISH).checked(new ConjunctionOpening(), body), body
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Sala jest wolna. Ale kuchnia jest zajęta.",
            "Zestaw zawiera:\n\n. latarkę,\n. a także koc.",
            "|===\n|Opcja |Uwaga\n\n|Karta\n|Ale tylko powyżej 10 zł\n|===",
            "Strażnik mówi:\n\n\"`Ale muzeum jest zamknięte.`\"",
            "Opłata obejmuje salę.\n\n(Ale kuchnia kosztuje dodatkowo.)",
            ".Ale tytuł bloku\nSala mieści 80 osób.",
            "[verse]\n____\nAle noc była długa.\n____",
            "[quote]\n____\nAle muzeum jest zamknięte.\n____",
            "----\nAle muzeum jest zamknięte.\n----",
            "Aleja Róż prowadzi do parku.\n\nBonifikata obejmuje dzieci.",
            "A. Nowak podpisał umowę.",
            "I. Wstęp opisuje cel dokumentu.",
            "A) pierwsza opcja obejmuje salę.",
            "A4 to standardowy format kartki.",
            "Aby każdy wynik pozostał przypisany do próbki, laboratorium nadaje jej numer.",
            "Żeby wejść do sali, pokaż bilet.",
            "Ponieważ sala jest zajęta, spotkanie odbędzie się w sali 4.",
            "Lista podaje każdy rekord, aby czytelnik mógł sprawdzić źródło.",
            "But to angielskie słowo.\n\nAnd również nim jest.",
            "Sala jest otwarta codziennie.\n\n10:00 - 22:00"
        }
    )
    void leavesOtherPolishParagraphsAlone(String body) {
        assertEquals(
            List.of(), new LanguageText(this.root, Language.POLISH).checked(new ConjunctionOpening(), body), body
        );
    }

    private static Stream<Arguments> englishOpenings() {
        return Stream.of(
            Arguments.of("The venue costs EUR 500 per day.\n\nBut cleaning costs extra.", 5, 1, BUT),
            Arguments.of("The hall seats 80 people.\n\nAnd the stage seats 12.", 5, 1, "And"),
            Arguments.of("Pay by card.\n\nOr pay in cash at the desk.", 5, 1, "Or"),
            Arguments.of("The hall is booked on Friday.\n\nSo the meeting moves to Room 4.", 5, 1, SO),
            Arguments.of("The fee covers the hall.\n\nYet the kitchen costs extra.", 5, 1, "Yet"),
            Arguments.of("The hall has no projector.\n\nNor does it have a screen.", 5, 1, "Nor"),
            Arguments.of("So that's why the meeting moves to Room 4.", 3, 1, SO),
            Arguments.of("The hall is booked.\n\nSo that is the plan for Friday.", 5, 1, SO),
            Arguments.of("Room 2 is booked.\n\nSo that leaves Room 4 free.", 5, 1, SO),
            Arguments.of("Room 4 has no screen.\n\nSo that won't work for the talk.", 5, 1, SO),
            Arguments.of("Room 4 has no screen.\n\nSo that cannot host the talk.", 5, 1, SO),
            Arguments.of("Room 4 has no screen.\n\nSo that isn't an option.", 5, 1, SO),
            Arguments.of("The rain was heavy.\n\nSo thatched roofs need repair.", 5, 1, SO),
            Arguments.of("But the kitchen costs extra.", 3, 1, BUT),
            Arguments.of("The hall is booked.\n\nSo, the meeting moves to Room 4.", 5, 1, SO),
            Arguments.of("The fee covers the hall.\n\n_But_ the kitchen costs extra.", 5, 2, BUT),
            Arguments.of(". The hall seats 80 people.\n. But the stage seats 12.", 4, 3, BUT),
            Arguments.of(
                ". The hall seats 80 people.\n+\nBut the stage seats 12.\n. The kitchen opens at 08:00.", 5, 1, "But"
            ),
            Arguments.of("* The hall is free.\n* But the kitchen is booked.", 4, 3, BUT),
            Arguments.of("The hall seats 80 people.\n\nNOTE: But the stage seats 12.", 5, 7, BUT),
            Arguments.of("The hall seats 80 people.\n\n====\nBut the stage seats 12.\n====", 6, 1, BUT)
        );
    }

    private static Stream<Arguments> englishPurposes() {
        return Stream.of(
            Arguments.of(
                "Each claim carries a citation.\n\nSo that readers can check the source, the list names every record.",
                5, 1, "So that"
            ),
            Arguments.of(
                "The hall is booked.\n\nSo as to keep it free, the meeting moves to Room 4.", 5, 1, "So as to"
            ),
            Arguments.of("So that the tenant can enter, the landlord leaves the keys.", 3, 1, "So that"),
            Arguments.of(
                "The form is short.\n\nSo that it can be read in a minute, it holds one page.", 5, 1, "So that"
            ),
            Arguments.of(
                "The hall seats 80 people.\n\n_So that_ guests can sit, staff set out chairs.", 5, 2, "So that"
            ),
            Arguments.of("The hall seats 80 people.\n\nSO THAT guests can sit, staff set out chairs.", 5, 1, "SO THAT"),
            Arguments.of(
                ". The hall seats 80 people.\n. So that guests can sit, staff set out chairs.", 4, 3, "So that"
            )
        );
    }

    private static Stream<Arguments> polishOpenings() {
        return Stream.of(
            Arguments.of("Sala kosztuje 500 zł za dzień.\n\nAle sprzątanie kosztuje dodatkowo.", 5, 1, ALE),
            Arguments.of("Sala mieści 80 osób.\n\nA scena mieści 12 osób.", 5, 1, "A"),
            Arguments.of("Sala mieści 80 osób.\n\nI scena mieści 12 osób.", 5, 1, "I"),
            Arguments.of("Opłata obejmuje salę.\n\nLecz kuchnia kosztuje dodatkowo.", 5, 1, "Lecz"),
            Arguments.of("Sala jest zajęta w piątek.\n\nWięc spotkanie odbędzie się w sali 4.", 5, 1, "Więc"),
            Arguments.of("Spotkanie odbędzie się w sali 4.\n\nBo sala główna jest zajęta.", 5, 1, "Bo"),
            Arguments.of(
                "Każde twierdzenie ma przypis.\n\nWięc czytelnik może sprawdzić źródło, a lista podaje każdy rekord.",
                5, 1, "Więc"
            ),
            Arguments.of("Ale kuchnia kosztuje dodatkowo.", 3, 1, ALE),
            Arguments.of("Sala jest zajęta.\n\nWięc, spotkanie odbędzie się w sali 4.", 5, 1, "Więc"),
            Arguments.of("Więc to jest plan na piątek.", 3, 1, "Więc"),
            Arguments.of(
                """
                    Każde twierdzenie ma przypis.

                    Więc żeby czytelnik mógł sprawdzić źródło, lista podaje każdy rekord.\
                    """,
                5, 1, "Więc"
            ),
            Arguments.of("Sala jest zajęta.\n\nWięc, aby wejść, pokaż bilet.", 5, 1, "Więc"),
            Arguments.of("Opłata obejmuje salę.\n\n_Ale_ kuchnia kosztuje dodatkowo.", 5, 2, ALE),
            Arguments.of(". Sala mieści 80 osób.\n. Ale scena mieści 12 osób.", 4, 3, ALE),
            Arguments.of(
                ". Sala mieści 80 osób.\n+\nAle scena mieści 12 osób.\n. Kuchnia jest otwarta od 08:00.", 5, 1, "Ale"
            ),
            Arguments.of("* Sala jest wolna.\n* Ale kuchnia jest zajęta.", 4, 3, ALE),
            Arguments.of("Sala mieści 80 osób.\n\nNOTE: Ale scena mieści 12 osób.", 5, 7, ALE),
            Arguments.of("Sala mieści 80 osób.\n\n====\nAle scena mieści 12 osób.\n====", 6, 1, ALE)
        );
    }

    private static String message(ProseSentenceMessage message, Language language, String opening) {
        return WordingCatalog.carried().text(message, language).formatted(opening);
    }

    private static void assertPlace(Finding finding, int line, int column, String word) {
        assertEquals(line, finding.span().startLine(), word);
        assertEquals(column, finding.span().startColumn(), word);
        assertEquals(column + word.length() - 1, finding.span().endColumn(), word);
    }
}
