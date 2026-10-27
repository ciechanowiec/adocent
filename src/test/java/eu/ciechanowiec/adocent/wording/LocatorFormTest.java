package eu.ciechanowiec.adocent.wording;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class LocatorFormTest {

    private static final int OPENING_QUOTE = 0x201C;

    private static final int CLOSING_QUOTE = 0x201D;

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', value = {
            "line 4|1", "wiersze 2-3|1", "report.pdf, pages 2-3|1", "strona 4|1",
            "section Payment Dates|1", "sekcja 2.1|1", "sheet Prices, row 4|2",
            "arkusz Prices, rows 2-3|2", "arkusz Prices, komórka A1|2", "sheet Prices, cell B2|2"
        }
    )
    void recognizesOnlyKeywordsAndRetainsTheirPositions(String locator, int count) {
        List<LocatorToken> tokens = LocatorForm.values().stream().flatMap(form -> form.tokens(locator).stream())
            .toList();
        assertEquals(count, tokens.size());
        for (LocatorToken located : tokens) {
            assertTrue(locator.substring(located.offset()).startsWith(located.term().written()));
        }
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"p. 4", "Prices!B7", "section \"Payment Dates\"", "section [2]", "section (Payment Dates)",
            "line 2-3"}
    )
    void leavesOtherLocatorFormsUnassessed(String locator) {
        assertTrue(LocatorForm.values().stream().allMatch(form -> form.tokens(locator).isEmpty()));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', value = {"sheet Prices, wiersz 3|1", "arkusz Prices, row 3|1", "arkusz Prices, wiersz 3|0"}
    )
    void checksMixedKeywordsWithoutChangingTheSheetName(String locator, int count) {
        assertEquals(
            count, LocatorForm.SHEET.tokens(locator).stream().filter(
                located -> located.term().problem(Language.POLISH).isPresent()
            ).count()
        );
    }

    @Test
    void leavesTypographicallyQuotedSectionNamesUnassessed() {
        String locator = "section " + Character.toString(OPENING_QUOTE) + "Payment Dates"
            + Character.toString(CLOSING_QUOTE);
        assertTrue(LocatorForm.SECTION.tokens(locator).isEmpty());
    }

    @Test
    void preservesAFileNameThatCouldAlsoLookLikeASectionLocator() {
        assertTrue(LocatorForm.read("section Notes, wiersz 3").isEmpty());
        assertEquals(1, LocatorForm.read("notes.txt, wiersz 3").size());
    }

    @Test
    void recognizesStatutoryKeywordsOnlyInCompleteOrderedLocators() {
        String locator = " art. 21^2^ § 1 ust. 2 pkt 3 ppkt a lit. b tiret drugie zd. 1 ";
        List<LocatorToken> tokens = LocatorForm.read(locator);
        assertEquals(8, tokens.size());
        for (LocatorToken located : tokens) {
            assertTrue(locator.substring(located.offset()).startsWith(located.term().written()));
            assertTrue(located.term().problem(Language.ENGLISH).isEmpty());
            assertTrue(located.term().problem(Language.POLISH).isEmpty());
        }
        assertTrue(LocatorForm.read("art. 1 k.s.h.").isEmpty());
        assertTrue(LocatorForm.read("art.1").isEmpty());
    }

    @Test
    void recognizesParagraphRootsWithoutRequiringAnArticleKeyword() {
        String locator = "§ 1 ust. 2 pkt 3";
        List<LocatorToken> words = LocatorForm.read(locator);
        assertEquals(3, words.size());
        for (LocatorToken located : words) {
            assertTrue(locator.substring(located.offset()).startsWith(located.term().written()));
        }
        assertTrue(LocatorForm.read("§ 1 r.s.k.").isEmpty());
    }
}
