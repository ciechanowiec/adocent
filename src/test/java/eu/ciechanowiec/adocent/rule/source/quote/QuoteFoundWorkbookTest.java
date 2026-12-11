package eu.ciechanowiec.adocent.rule.source.quote;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.source.entry.SourceWorkspace;
import eu.ciechanowiec.adocent.rule.source.workbook.HostileWorkbooks;
import eu.ciechanowiec.adocent.rule.source.workbook.PricedWorkbooks;
import eu.ciechanowiec.adocent.rule.source.workbook.WorkbookFiles;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * The whole-file quote search reads a workbook as its cells in the order of the grid. Each test pairs
 * a quote whose outcome that reading changed against the installed baseline of 24 September 2026
 * (logs/source-workbook-2026-09-24, run baseline-runtime-01) with a quote whose outcome it kept.
 */
@ParameterizedClass
@EnumSource(Language.class)
class QuoteFoundWorkbookTest {

    private static final String SHEET = "<sheet name=\"Terms\" sheetId=\"1\" r:id=\"rId1\"/>";

    private static final String ROWS = "<row r=\"1\"><c r=\"A1\" t=\"s\"><v>0</v></c></row>"
        + "<row r=\"2\"><c r=\"A2\" t=\"s\"><v>2</v></c></row>";

    private static final List<String> SHARED = List.of(
        "<r><t>Week</t></r><r><rPr><b/></rPr><t>ly</t></r><r><t xml:space=\"preserve\"> reviews apply.</t></r>",
        "<t>No cell uses this string.</t>", "<t>Returns are accepted.</t>"
    );

    private static final String NOTED = "<table:table table:name=\"Terms\"><table:table-row>"
        + "<table:table-cell office:value-type=\"string\"><office:annotation><text:p>Checked against the catalog."
        + "</text:p></office:annotation><text:p>Prices include <text:span>ta</text:span>x.</text:p>"
        + "</table:table-cell></table:table-row></table:table>";

    /*
     * Stored numbers and the stored results of formulas were missing before and are found now, while
     * the shown form of a number stays missing, since the office format stores no shown text.
     */
    private final Language language;

    QuoteFoundWorkbookTest(Language language) {
        this.language = language;
    }

    @Test
    void findsTheStoredNumbersOfAnOfficeWorkbookAndNotTheirShownForms(@TempDir Path root) {
        assertEquals(
            List.of(
                QuoteOutcome.VERIFIED, QuoteOutcome.VERIFIED, QuoteOutcome.VERIFIED, QuoteOutcome.VERIFIED,
                QuoteOutcome.MISSING, QuoteOutcome.MISSING, QuoteOutcome.MISSING
            ),
            outcomes(
                root, WorkbookFiles.written(root, ".xlsx", PricedWorkbooks.office()),
                List.of("59.8", "46162", "119.6", "Oak chair in stock", "59.80", "2026-05-20", "TRUE")
            )
        );
    }

    /*
     * Two strings next to one another in the grid were missing when the table of shared strings put
     * others between them, and two strings next to one another in that table but not in the grid were
     * found. The grid decides now.
     */
    @Test
    void readsAdjacentCellsInTheOrderOfTheGridRatherThanOfTheStringTable(@TempDir Path root) {
        assertEquals(
            List.of(QuoteOutcome.VERIFIED, QuoteOutcome.MISSING, QuoteOutcome.VERIFIED),
            outcomes(
                root, WorkbookFiles.written(root, ".xlsx", PricedWorkbooks.office()),
                List.of(
                    "Pine table Oak chair in stock", "Discontinued: walnut desk. Pine table",
                    "Delivery is weekly. Oak chair"
                )
            )
        );
    }

    /*
     * A string split into runs in the middle of a word was missing and is found now, and a string no
     * cell uses was found and is missing now.
     */
    @Test
    void joinsTheRunsOfAStringAndLeavesOutStringsNoCellUses(@TempDir Path root) {
        byte[] bytes = WorkbookFiles.office(SHEET, List.of(ROWS), SHARED);
        assertEquals(
            List.of(QuoteOutcome.VERIFIED, QuoteOutcome.MISSING, QuoteOutcome.VERIFIED),
            outcomes(
                root, WorkbookFiles.written(root, ".xlsx", bytes),
                List.of(
                    "Weekly reviews apply.", "No cell uses this string.", "Weekly reviews apply. Returns are accepted."
                )
            )
        );
    }

    /*
     * The literal text of a number format was found and is missing now, a span in the middle of a
     * word was missing and is found now, and a comment and the shown form of a number stay found.
     */
    @Test
    void leavesOutTheTextOfNumberFormatsAndKeepsCommentsSearchable(@TempDir Path root) {
        assertEquals(
            List.of(QuoteOutcome.MISSING, QuoteOutcome.VERIFIED, QuoteOutcome.VERIFIED),
            outcomes(
                root, WorkbookFiles.written(root, ".ods", WorkbookFiles.open(NOTED)),
                List.of("% of stock", "Prices include tax.", "Checked against the catalog.")
            )
        );
        assertEquals(
            List.of(QuoteOutcome.VERIFIED, QuoteOutcome.VERIFIED),
            outcomes(root, WorkbookFiles.written(root, ".ods", PricedWorkbooks.open()), List.of("59.80", "59.8"))
        );
    }

    /*
     * A workbook asking for more than a workbook is read into was not read differently before only
     * because its numbers and repeated strings were left out. It is read as no text now, so the quote
     * is left to be verified by eye rather than the run failing.
     */
    @Test
    void readsAWorkbookAskingForMoreThanTheLimitsAsUnreadable(@TempDir Path root) {
        assertEquals(
            List.of(QuoteOutcome.UNREADABLE),
            outcomes(root, WorkbookFiles.written(root, ".xlsx", HostileWorkbooks.fanout()), List.of("word word"))
        );
    }

    private List<QuoteOutcome> outcomes(Path root, String archived, List<String> quotes) {
        String claims = IntStream.range(0, quotes.size())
            .mapToObj(
                index -> "Claim %d.footnote:key%d[<<copy>>, row 1: \"+%s+\".]".formatted(
                    index, index, quotes.get(index)
                )
            ).collect(Collectors.joining("\n\n"));
        String document = """
            = Notes

            %s

            [[sources]]
            == Sources

            . [[copy,Source Copy]]_Source Copy_
            [horizontal.source-fields]
            Title:: Source copy
            Type:: Workbook
            Archived as:: `%s`
            SHA-256:: `+aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa+`
            """.formatted(claims, archived);
        return new QuoteEvidence(new SourceWorkspace(root, this.language).reading(document))
            .checks()
            .stream()
            .map(QuoteCheck::outcome)
            .toList();
    }
}
