package eu.ciechanowiec.adocent.document.inline;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A quote is read without its delimiters and language role, and a role inside the delimiters is moved.
 */
class DelimitedQuoteTest {

    private static final int LONG_QUOTE_REPETITIONS = 1000;

    private static final String CORRECTED = """
        "+[.lang-pl]#Wstęp wolny#+"         | "[.lang-pl]#+Wstęp wolny+#"
        "+[.lang-en]##Free admission##+"    | "[.lang-en]#+Free admission+#"
        "+[.lang-pl]_Wstęp wolny_+"         | "[.lang-pl]#+Wstęp wolny+#"
        "+[.lang-en]**Free admission**+"    | "[.lang-en]#+Free admission+#"
        "+[.lang-pl]#pokój nr#5 wolny#+"    | "[.lang-pl]#+pokój nr#5 wolny+#"
        "+[.lang-pt-BR]#Entrada livre#+"    | "[.lang-pt-BR]#+Entrada livre+#"
        """;

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Wstęp wolny", "Wstęp wolny; <<other>>, p. 2", "Napis \"Wstęp wolny\" wisi", "1 + 1 i C++",
            "Pokój #5 i #6", "Pole [...] puste", "[.lang-en]#Free# admission", "Wstęp\nwolny"
        }
    )
    void readsTheSameWordingWithAndWithoutALanguageRole(String wording) {
        assertEquals(
            Optional.of(new DelimitedQuote("", wording)), DelimitedQuote.read("\"+" + wording + "+\"")
        );
        assertEquals(
            Optional.of(new DelimitedQuote("[.lang-pl]", wording)),
            DelimitedQuote.read("\"[.lang-pl]#+" + wording + "+#\"")
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "\"Wstęp wolny\"", "+Wstęp wolny+", "\"[.lang-pl]#Wstęp wolny#\"", "[.lang-pl]#+Wstęp wolny+#",
            "\"[.lang-pl]#+Wstęp wolny+\"", "\"[.lang-pl]+Wstęp wolny+\"", "\"[.big]#+Wstęp wolny+#\"",
            "\"+Wstęp+\" wolny", "\"[.lang-pl]#+Wstęp+#\" wolny"
        }
    )
    void readsNoQuoteWithoutBothPairsOfDelimiters(String written) {
        assertEquals(Optional.empty(), DelimitedQuote.read(written));
        assertEquals(Optional.empty(), DelimitedQuote.corrected(written));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = CORRECTED)
    void movesARoleThatWrapsTheWholeQuoteAroundThePlusSigns(String written, String corrected) {
        assertEquals(Optional.empty(), DelimitedQuote.read(written));
        assertEquals(Optional.of(corrected), DelimitedQuote.corrected(written));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "\"+[.lang-pl]#Wstęp# wolny+\"", "\"+Napis [.lang-pl]#Wstęp wolny#+\"",
            "\"+[.lang-pl]#Wstęp# i [.lang-en]#admission#+\"", "\"+[.lang-pl]##Wstęp## i [.lang-en]##free##+\"",
            "\"+[.lang-pl]+\"", "\"+[.lang-pl]##+\"", "\"+[.big]#Wstęp wolny#+\"", "\"+#Wstęp wolny#+\"",
            "\"[.lang-pl]#+[.lang-pl]#Wstęp wolny#+#\""
        }
    )
    void keepsSimilarCharactersOfTheSource(String written) {
        assertEquals(Optional.empty(), DelimitedQuote.corrected(written));
        assertEquals(
            written, DelimitedQuote.read(written).map(quote -> quote.around("+" + quote.wording() + "+")).orElseThrow()
        );
    }

    @Test
    void endsAMarkedQuoteOnlyAtItsOwnClosingDelimiters() {
        String text = "x \"[.lang-pl]#+a +\" b; c] d+#\" y";
        assertEquals(OptionalInt.of(text.length() - 2), DelimitedQuote.end(text, 2));
        assertEquals(OptionalInt.empty(), DelimitedQuote.end(text, 0));
        assertEquals(OptionalInt.empty(), DelimitedQuote.end("\"[.lang-pl]#+a+\"", 0));
    }

    @Test
    void readsLongQuotesWithoutRecursivePatternGrowth() {
        String wording = "Wstęp wolny. ".repeat(LONG_QUOTE_REPETITIONS).strip();
        assertEquals(
            wording, DelimitedQuote.read("\"[.lang-pl]#+" + wording + "+#\"").map(DelimitedQuote::wording).orElseThrow()
        );
        assertEquals(
            Optional.of("\"[.lang-pl]#+" + wording + "+#\""),
            DelimitedQuote.corrected("\"+[.lang-pl]#" + wording + "#+\"")
        );
    }
}
