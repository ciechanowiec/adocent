package eu.ciechanowiec.adocent.rule.source.search;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.rule.source.locator.LineAddress;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The lines of an archived text file are counted the way version control counts them and are kept
 * where they fall in the collapsed text a quote is searched for in.
 */
class SourceLinesTest {

    private static final char BYTE_ORDER_MARK = 0xFEFF;

    private static final String CODE = "import json\nfrom shop import Client\n\ndef store(order):\n    return order\n";

    private static final String DEFINITION = "def store(order):";

    private static final String BOTH = "def store(order): return order";

    private static final String BREAK = "\n";

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', value = {
            "a|1", "a~n|1", "a~nb|2", "a~nb~n|2", "a~r~nb~r~n|2", "a~rb|1", "a~n~n|2", "~n~na|3", "a b|1",
            "a~tb~fc|1"
        }
    )
    void countsLinesEndedByLineFeedsAlone(String text, int count) {
        assertEquals(count, SourceLines.of(unescaped(text)).count());
    }

    @ParameterizedTest
    @ValueSource(strings = {"~n", "~r~n"})
    void findsTheQuoteOnTheLineItStandsOnWhateverTheEnding(String ending) {
        SourceLines lines = SourceLines.of(CODE.replace(BREAK, unescaped(ending)));
        assertEquals(5, lines.count());
        assertTrue(lines.carries(DEFINITION, new LineAddress(4, 4)));
        assertFalse(lines.carries(DEFINITION, new LineAddress(2, 2)));
        assertFalse(lines.carries(DEFINITION, new LineAddress(3, 3)));
        assertEquals(List.of(new LineAddress(4, 4)), lines.occurrences(DEFINITION));
    }

    @ParameterizedTest
    @ValueSource(strings = {"~n", "~r~n"})
    void asksARangeForAQuoteRunningOntoTheNextLine(String ending) {
        SourceLines lines = SourceLines.of(CODE.replace(BREAK, unescaped(ending)));
        assertFalse(lines.carries(BOTH, new LineAddress(4, 4)));
        assertTrue(lines.carries(BOTH, new LineAddress(4, 5)));
        assertTrue(lines.carries(BOTH, new LineAddress(1, 5)));
        assertFalse(lines.carries(BOTH, new LineAddress(3, 4)));
        assertEquals(List.of(new LineAddress(4, 5)), lines.occurrences(BOTH));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            BYTE_ORDER_MARK + "first line~nlast line", "first line~nlast line",
            BYTE_ORDER_MARK + "first line~r~nlast line"
        }
    )
    void readsAByteOrderMarkAndAMissingFinalEndingAsNoLineOfTheirOwn(String text) {
        SourceLines lines = SourceLines.of(unescaped(text));
        assertEquals(2, lines.count());
        assertTrue(lines.carries("first line", new LineAddress(1, 1)));
        assertTrue(lines.carries("last line", new LineAddress(2, 2)));
        assertFalse(lines.carries("last line", new LineAddress(1, 1)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"one~rtwo~nthree", "one two~nthree"})
    void keepsALoneCarriageReturnAndALineSeparatorInsideTheirLine(String text) {
        SourceLines lines = SourceLines.of(unescaped(text));
        assertEquals(2, lines.count());
        assertTrue(lines.carries("two", new LineAddress(1, 1)));
        assertFalse(lines.carries("three", new LineAddress(1, 1)));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', value = {
            "x = 1~nx = 1~nx = 1~nx = 1~n|x = 1|3", "x = 1 x = 1~nx = 1~n|x = 1|2", "nothing here~n|x = 1|0"
        }
    )
    void namesTheFirstPlacesAQuoteStandsOnOneForEachLine(String text, String quote, int shown) {
        List<LineAddress> found = SourceLines.of(unescaped(text)).occurrences(quote);
        assertEquals(shown, found.size());
        assertEquals(found.stream().map(LineAddress::first).distinct().count(), found.size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"~tdef   store(order):  ~n", "   ~n~t def store(order):~n"})
    void collapsesIndentationAndInnerSpacingTheWayTheWholeFileSearchDoes(String text) {
        SourceLines lines = SourceLines.of(unescaped(text));
        List<LineAddress> found = lines.occurrences(DEFINITION);
        assertEquals(1, found.size());
        assertTrue(lines.carries(DEFINITION, found.getFirst()));
    }

    @ParameterizedTest
    @CsvSource(
        {
            "service.py, true", "notes.txt, true", "Makefile, true", "data.csv, true", "repo.tar, false",
            "REPO.TAR, false", "repo.tgz, false", "repo.tar.gz, false", "repo.tar.bz2, false", "repo.tar.xz, false",
            "repo.zip, false", "tool.jar, false", "repo.7z, false", "report.pdf, false", "page.html, false",
            "letter.docx, false", "mail.eml, false", "scan.png, false"
        }
    )
    void readsTheLinesOfASingleFileReadAsWrittenOnly(String name, boolean numbered) {
        assertEquals(numbered, SourceLines.numbered(Path.of(name)));
    }

    /*
     * Line endings and other control characters are written as a tilde and a letter, because the
     * sources of a parameterized test would read the characters themselves as the ends of rows.
     */
    private static String unescaped(String written) {
        return written.replace("~n", BREAK)
            .replace("~r", "\r")
            .replace("~t", "\t")
            .replace("~f", "\f");
    }
}
