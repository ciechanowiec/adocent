package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.SourceLocatorMessage;
import eu.ciechanowiec.adocent.rule.source.entry.SourceReading;
import eu.ciechanowiec.adocent.rule.source.entry.SourceWorkspace;
import eu.ciechanowiec.adocent.rule.source.locator.Worded;
import eu.ciechanowiec.adocent.rule.source.workbook.PricedWorkbooks;
import eu.ciechanowiec.adocent.rule.source.workbook.WorkbookFiles;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A sheet locator of a quote found in an archived workbook must name cells carrying the whole quote
 * without cutting a number, and a sheet the workbook has, and every other locator, format and outcome
 * is left to the rules that already own it.
 */
@ParameterizedClass
@EnumSource(Language.class)
class QuoteLocatedWorkbookTest {

    private static final String OPENING = "The chair is listed.footnote:sheet[<<sheet>>, ";

    private static final String CHAIR = "Oak chair";

    private static final String XLSX = ".xlsx";

    private static final String ODS = ".ods";

    private static final String PRICES = "Prices";

    private static final int LAST_ROW = 1_048_576;

    private final Language language;

    QuoteLocatedWorkbookTest(Language language) {
        this.language = language;
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "sheet Prices, row 2", "sheet Prices, rows 1-3", "sheet Prices, cell A2", "arkusz Prices, wiersz 2",
            "arkusz Prices, wiersze 2-2", "arkusz Prices, komórka A2", "sheet prices, row 2", "sheet NOTES, cell A2",
            "sheet Price list, cell A1", "Prices!A3", "page 2", "line 3", "Sheet Prices, row 3", "sheet Prices",
            "sheet Prices, column A", "sheet \"Prices\", row 3", "sheet 'Price list', row 3", "sheet `Notes`, cell B9",
            "sheet  Prices, row 3", "sheet Prices , row 3"
        }
    )
    void acceptsCellsCarryingTheQuoteAndLeavesOtherLocatorsUnread(String locator, @TempDir Path root) {
        assertEquals(List.of(), office(root, locator, CHAIR));
        assertEquals(List.of(), open(root, locator, CHAIR));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"sheet Prices, row 3", "arkusz Archive, wiersz 1", "sheet Notes, rows 3-9", "sheet prices, row 1"}
    )
    void rejectsRowsThatDoNotCarryAQuoteTheWorkbookCarriesElsewhere(String locator, @TempDir Path root) {
        Worded places = SourceSaid.listed(
            SourceSaid.rows(PRICES, "2"), SourceSaid.rows(PRICES, "4"), SourceSaid.rows("Notes", "2")
        );
        for (String suffix : List.of(XLSX, ODS)) {
            List<Finding> found = findings(root, archived(root, suffix), locator, CHAIR);
            assertEquals(1, found.size());
            assertEquals(this.elsewhere(locator, WorkbookFiles.PATH + suffix, places), found.getFirst().message());
            assertEquals(3, found.getFirst().span().startLine());
            assertEquals(OPENING.length() + 1, found.getFirst().span().startColumn());
            assertEquals(OPENING.length() + locator.length(), found.getFirst().span().endColumn());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"sheet Prices, cell B2", "arkusz Notes, komórka B2"})
    void rejectsACellThatDoesNotCarryTheQuoteAndNamesTheCellsThatDo(String locator, @TempDir Path root) {
        assertEquals(
            List.of(
                this.elsewhere(
                    locator, WorkbookFiles.PATH + XLSX, SourceSaid.listed(
                        SourceSaid.cell(PRICES, "A2"), SourceSaid.cell(PRICES, "A4"), SourceSaid.cell("Notes", "A2")
                    )
                )
            ),
            messages(office(root, locator, CHAIR))
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "sheet Prices, cell B2|59.8", "sheet Prices, row 2|Oak chair 59.8 46162 1", "sheet Prices, cell C2|46162",
            "sheet Prices, cell D2|1", "sheet Prices, cell A4|Oak chair in stock", "sheet Prices, cell B4|119.6",
            "sheet Price list, row 1|61.5", "sheet Prices, cell A6|Prices include tax.",
            "sheet Archive, row 1|Discontinued: walnut desk."
        }
    )
    void acceptsTheStoredValueOfEveryKindOfOfficeCellWhereItStands(String locator, String quote, @TempDir Path root) {
        assertEquals(List.of(), office(root, locator, quote));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "sheet Prices, cell B2|59.80", "sheet Prices, row 2|Oak chair 59.80 2026-05-20 TRUE",
            "sheet Prices, cell A4|Oak chair in stock", "sheet Prices, cell B4|119.60", "sheet Prices, cell B8|ditto",
            "sheet Prices, cell B7|ditto", "sheet Prices, rows 7-8|ditto", "sheet Prices, cell A6|Prices include tax."
        }
    )
    void acceptsTheShownTextOfEveryKindOfOpenCellWhereItStands(String locator, String quote, @TempDir Path root) {
        assertEquals(List.of(), open(root, locator, quote));
    }

    @Test
    void namesWhereAValueStandsWhenTheLocatorNamesAnotherCell(@TempDir Path root) {
        String path = WorkbookFiles.PATH + XLSX;
        assertEquals(
            List.of(this.elsewhere("sheet Prices, cell B6", path, SourceSaid.cell(PRICES, "A6"))),
            messages(office(root, "sheet Prices, cell B6", "Prices include tax."))
        );
        assertEquals(
            List.of(this.elsewhere("sheet Prices, row 1", path, SourceSaid.rows("Archive", "1"))),
            messages(office(root, "sheet Prices, row 1", "Discontinued: walnut desk."))
        );
        assertEquals(
            List.of(this.elsewhere("sheet Prices, cell B4", path, SourceSaid.cell(PRICES, "B2"))),
            messages(office(root, "sheet Prices, cell B4", "59.8"))
        );
        assertEquals(
            List.of(this.elsewhere("sheet Prices, cell C9", WorkbookFiles.PATH + ODS, SourceSaid.cell(PRICES, "A7"))),
            messages(open(root, "sheet Prices, cell C9", "ditto"))
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            ".xlsx|sheet Prices, cell B2|59", ".xlsx|sheet Prices, row 2|9.8 461", ".ods|sheet Prices, cell B2|59.8",
            ".xlsx|sheet Prices, row 6|Prices include tax. Delivery is weekly."
        }
    )
    void rejectsAQuoteThatCutsANumberOrCrossesASheet(String suffix, String locator, String quote, @TempDir Path root) {
        assertEquals(
            List.of(
                SourceSaid.said(
                    this.language, SourceLocatorMessage.CELLS_SCATTERED, locator, WorkbookFiles.PATH + suffix
                )
            ),
            messages(findings(root, archived(root, suffix), locator, quote))
        );
    }

    @Test
    void rejectsASheetTheWorkbookDoesNotHave(@TempDir Path root) {
        for (String suffix : List.of(XLSX, ODS)) {
            assertEquals(
                List.of(
                    SourceSaid.said(
                        this.language, SourceLocatorMessage.WORKSHEET_NONE, "arkusz Budget, wiersz 2",
                        WorkbookFiles.PATH + suffix, SourceSaid.listed(
                            Worded.fixed("\"Prices\""), Worded.fixed("\"Notes\""), Worded.fixed("\"Archive\""),
                            Worded.fixed("\"Price list\"")
                        )
                    )
                ),
                messages(findings(root, archived(root, suffix), "arkusz Budget, wiersz 2", CHAIR))
            );
        }
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "sheet Prices, row 0", "sheet Prices, rows 3-2", "sheet Prices, row 1048577", "sheet Prices, cell XFE1",
            "arkusz Prices, komórka A0", "sheet Prices, row 99999999999999999999"
        }
    )
    void rejectsCellsOutsideTheGrid(String locator, @TempDir Path root) {
        assertEquals(
            List.of(
                SourceSaid.said(
                    this.language, SourceLocatorMessage.CELLS_BEYOND, locator, WorkbookFiles.PATH + XLSX, LAST_ROW,
                    "XFD"
                )
            ), messages(office(root, locator, CHAIR))
        );
    }

    @Test
    void leavesASheetNameFittingSeveralSheetsInAnotherCaseUnread(@TempDir Path root) {
        String sheets
            = "<sheet name=\"Prices\" sheetId=\"1\" r:id=\"rId1\"/>"
                + "<sheet name=\"PRICES\" sheetId=\"2\" r:id=\"rId2\"/>";
        String row = "<row r=\"1\"><c r=\"A1\" t=\"inlineStr\"><is><t>Oak chair</t></is></c></row>";
        byte[] bytes = WorkbookFiles.office(sheets, List.of(row, row), List.of());
        assertEquals(
            List.of(), findings(root, WorkbookFiles.written(root, XLSX, bytes), "sheet prices, row 9", CHAIR)
        );
        assertEquals(
            1, findings(root, WorkbookFiles.written(root, XLSX, bytes), "sheet PRICES, row 9", CHAIR).size()
        );
    }

    @Test
    void leavesAQuoteMissingFromTheWorkbookToTheRuleAboutTheQuote(@TempDir Path root) {
        assertEquals(List.of(), office(root, "sheet Budget, row 2", "Walnut desk"));
        assertEquals(List.of(), office(root, "sheet Prices, row 2", "59.80"));
    }

    @Test
    void leavesFilesOfEveryOtherKindUnreadByTheirCells(@TempDir Path root) {
        assertEquals(
            List.of(), findings(
                root, WorkbookFiles.written(root, ".xlsm", PricedWorkbooks.office()), "sheet Prices, row 3", CHAIR
            )
        );
        assertEquals(
            List.of(), findings(
                root, WorkbookFiles.written(root, ".odt", PricedWorkbooks.open()), "sheet Prices, row 3", CHAIR
            )
        );
        byte[] text = "Oak chair\nPine table\n".getBytes(StandardCharsets.UTF_8);
        assertEquals(
            List.of(), findings(root, WorkbookFiles.written(root, ".csv", text), "sheet prices, row 2", CHAIR)
        );
    }

    private List<Finding> office(Path root, String locator, String quote) {
        return findings(root, archived(root, XLSX), locator, quote);
    }

    private List<Finding> open(Path root, String locator, String quote) {
        return findings(root, archived(root, ODS), locator, quote);
    }

    private List<Finding> findings(Path root, String path, String locator, String quote) {
        SourceReading reading = new SourceWorkspace(root, this.language).reading(document(path, locator, quote));
        return new QuoteLocated(new ProjectEvidence(reading.repository())).findings(reading.parsed());
    }

    private static String archived(Path root, String suffix) {
        return WorkbookFiles.written(root, suffix, PricedWorkbooks.of(suffix));
    }

    private static List<String> messages(List<Finding> found) {
        return found.stream().map(Finding::message).toList();
    }

    private static String document(String archived, String locator, String quote) {
        return """
            = Notes

            %s%s: "+%s+".]

            [[sources]]
            == Sources

            . [[sheet,Price List]]_Price List_
            [horizontal.source-fields]
            Title:: Price list
            Type:: Workbook
            Archived as:: `%s`
            SHA-256:: `+aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa+`
            """.formatted(OPENING, locator, quote, archived);
    }

    private String elsewhere(String locator, String path, Worded places) {
        return SourceSaid.said(this.language, SourceLocatorMessage.CELLS_ELSEWHERE, locator, path, places);
    }
}
