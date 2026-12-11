package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.source.entry.SourceReading;
import eu.ciechanowiec.adocent.rule.source.entry.SourceWorkspace;
import eu.ciechanowiec.adocent.rule.source.locator.Worded;
import eu.ciechanowiec.adocent.rule.source.pdf.PagedPdf;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A page locator of a quote found in the text layer of an archived page-described document must lead
 * to the quote, counting the pages of the file or reading the numbers the pages print, and every other
 * locator, format and outcome is left to the rules that already own it.
 */
@ParameterizedClass
@EnumSource(Language.class)
class QuoteLocatedPdfTest {

    private static final String PATH = ".adocent/resources/sources/report.pdf";

    private static final String OPENING = "The gate is open.footnote:report[<<report>>, ";

    private static final String GATE = "The gate is open.";

    private static final String THIRD = "page 3";

    private static final String REVENUE = "Revenue rose to twelve million.";

    private static final String ACROSS = "The gate is open. Revenue rose";

    private static final int PLAIN_PAGES = 5;

    private static final Worded THREE_PAGES = SourceSaid.listed(
        SourceSaid.pages("1"), SourceSaid.pages("3"), SourceSaid.pages("4")
    );

    private static final int ARTICLE_PAGES = 4;

    /*
     * Five pages printing no numbers of their own, so only the count of the file numbers them.
     */
    private static final PagedPdf PLAIN = new PagedPdf(
        List.of(
            List.of("Annual Report"), List.of("Contents"), List.of(GATE), List.of(REVENUE),
            List.of("The report ends here.")
        ),
        false
    );

    /*
     * A report numbering its front matter apart: the pages print i, ii, 1, 2 and 3, and its page
     * labels say the same.
     */
    private static final PagedPdf NUMBERED = new PagedPdf(
        List.of(
            List.of("Annual Report", "i"), List.of("Contents", "ii"), List.of(GATE, "1"), List.of(REVENUE, "2"),
            List.of("The report ends here.", "3")
        ),
        true
    );

    /*
     * An article printed on pages 245 to 248 of the journal it appeared in.
     */
    private static final PagedPdf ARTICLE = new PagedPdf(
        List.of(
            List.of("Journal of Gates 12 (2026)", "245"), List.of("246", GATE), List.of(REVENUE, "- 247 -"),
            List.of("Page 248")
        ),
        false
    );

    private final Language language;

    QuoteLocatedPdfTest(Language language) {
        this.language = language;
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            THIRD, "pages 2-3", "pages 3-5", "strona 3", "strony 1-3", "report.pdf, page 3", PATH + ", strony 3-4",
            "page 03", "p. 4", "Page 4", "s. 4", "str. 4", "page ii", "stronie 4", "page 4 of the file",
            "section 2", "line 1", "other.pdf, page 4", "page 4, section 2", "pages 4 - 5"
        }
    )
    void acceptsPagesCarryingTheQuoteAndLeavesOtherLocatorsUnread(String locator, @TempDir Path root) {
        assertEquals(List.of(), findings(root, PLAIN, locator, GATE));
    }

    @ParameterizedTest
    @ValueSource(strings = {"page 4", "strona 2", "pages 4-5", "strony 1-2", "report.pdf, page 5"})
    void rejectsPagesThatDoNotCarryAQuoteTheFileCarriesElsewhere(String locator, @TempDir Path root) {
        List<Finding> found = findings(root, PLAIN, locator, GATE);
        assertEquals(1, found.size());
        assertEquals(
            SourceSaid.pagesElsewhere(this.language, locator, PATH, SourceSaid.pages("3")), found.getFirst().message()
        );
        assertEquals(3, found.getFirst().span().startLine());
        assertEquals(OPENING.length() + 1, found.getFirst().span().startColumn());
        assertEquals(OPENING.length() + locator.length(), found.getFirst().span().endColumn());
    }

    @Test
    void asksARangeOfAQuoteRunningOntoTheNextPage(@TempDir Path root) {
        assertEquals(
            List.of(SourceSaid.pagesElsewhere(this.language, THIRD, PATH, SourceSaid.pages("3-4"))), messages(
                root, PLAIN, THIRD, ACROSS
            )
        );
        assertEquals(List.of(), findings(root, PLAIN, "pages 3-4", ACROSS));
        assertEquals(List.of(), findings(root, PLAIN, "strony 2-5", ACROSS));
    }

    @Test
    void rejectsPagesTheFileDoesNotHave(@TempDir Path root) {
        assertEquals(
            List.of(
                SourceSaid.noPages(this.language, "page 9", PATH, PLAIN_PAGES) + SourceSaid.unprinted(this.language)
            ), messages(root, PLAIN, "page 9", GATE)
        );
        assertEquals(
            List.of(
                SourceSaid.noPages(this.language, "strony 3-6", PATH, PLAIN_PAGES) + SourceSaid.unprinted(this.language)
            ), messages(root, PLAIN, "strony 3-6", GATE)
        );
        assertEquals(
            List.of(SourceSaid.noPages(this.language, "page 0", PATH, PLAIN_PAGES)), messages(
                root, PLAIN, "page 0", GATE
            )
        );
        assertEquals(
            List.of(SourceSaid.noPages(this.language, "page 2", PATH, 1) + SourceSaid.unprinted(this.language)),
            messages(root, new PagedPdf(List.of(List.of(GATE)), false), "page 2", GATE)
        );
        assertEquals(
            List.of(SourceSaid.noPages(this.language, "pages 3-2", PATH, PLAIN_PAGES)), messages(
                root, PLAIN, "pages 3-2", GATE
            )
        );
        assertEquals(
            List.of(
                SourceSaid.noPages(this.language, "page 99999999999999999999", PATH, PLAIN_PAGES) + SourceSaid
                    .unprinted(this.language)
            ),
            messages(root, PLAIN, "page 99999999999999999999", GATE)
        );
    }

    /*
     * The front matter of the report is numbered apart, so the page printing 1 is the third page of
     * the file, and a locator may name the quote's page either way.
     */
    @ParameterizedTest
    @ValueSource(strings = {"page 1", THIRD, "strona 1", "pages 1-2", "strony 3-4"})
    void acceptsThePrintedOrTheCountedPageOfAReportWithFrontMatter(String locator, @TempDir Path root) {
        assertEquals(List.of(), findings(root, NUMBERED, locator, GATE));
    }

    @ParameterizedTest
    @ValueSource(strings = {"page 2", "strona 5", "page 4", "pages 4-5"})
    void rejectsAPageOfAReportWithFrontMatterThatNeitherCountsNorPrints(String locator, @TempDir Path root) {
        assertEquals(
            List.of(SourceSaid.pagesElsewhere(this.language, locator, PATH, SourceSaid.pages("3"))), messages(
                root, NUMBERED, locator, GATE
            )
        );
        assertEquals(
            List.of(
                SourceSaid.noPages(this.language, "page 6", PATH, PLAIN_PAGES) + SourceSaid.unprinted(this.language)
            ), messages(root, NUMBERED, "page 6", GATE)
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "page 246|0", "strona 246|0", "pages 245-246|0", "page 2|0", "pages 1-2|0", "page 245|1", "page 247|1",
            "pages 247-248|1"
        }
    )
    void readsThePagesAnArticleWasPrintedOn(String locator, int count, @TempDir Path root) {
        List<String> found = messages(root, ARTICLE, locator, GATE);
        assertEquals(count, found.size());
        found.forEach(
            message -> assertEquals(
                SourceSaid.noPages(this.language, locator, PATH, ARTICLE_PAGES) + SourceSaid.unprinted(this.language),
                message
            )
        );
    }

    /*
     * A quote running from the page printing 246 onto the one printing 247 needs both printed numbers,
     * as it needs both counted ones.
     */
    @Test
    void asksBothPrintedNumbersOfAQuoteRunningOntoTheNextPage(@TempDir Path root) {
        assertEquals(List.of(), findings(root, ARTICLE, "pages 246-247", ACROSS));
        assertEquals(List.of(), findings(root, ARTICLE, "pages 2-3", ACROSS));
        assertEquals(
            List.of(
                SourceSaid.noPages(this.language, "page 246", PATH, ARTICLE_PAGES) + SourceSaid.unprinted(this.language)
            ), messages(root, ARTICLE, "page 246", ACROSS)
        );
    }

    /*
     * A number standing on its own is a printed page number even when the page prints it for another
     * reason, which is a recorded limit, while a part of a decimal or grouped number or of a word is not.
     */
    @Test
    void readsOnlyNumbersStandingOnTheirOwnAsPrintedNumbers(@TempDir Path root) {
        PagedPdf figures = new PagedPdf(
            List.of(List.of("Intro"), List.of(GATE, "Growth was 1.5 percent, 2,000 units, A4 and v3."), List.of("End")),
            false
        );
        assertEquals(List.of(), findings(root, figures, "page 2", GATE));
        List.of("page 5", "page 2000", "page 4", THIRD, "page 1").forEach(
            locator -> assertEquals(1, findings(root, figures, locator, GATE).size(), locator)
        );
        PagedPdf stray = new PagedPdf(List.of(List.of("Intro"), List.of("Revenue rose to 12 million.")), false);
        assertEquals(List.of(), findings(root, stray, "page 12", "Revenue rose"));
    }

    @Test
    void namesUpToThreePagesAndCountsAnEmptyPage(@TempDir Path root) {
        PagedPdf repeated = new PagedPdf(
            List.of(List.of(GATE), List.of(), List.of(GATE), List.of(GATE), List.of(GATE), List.of("End")), false
        );
        assertEquals(
            List.of(SourceSaid.pagesElsewhere(this.language, "page 6", PATH, THREE_PAGES)),
            messages(root, repeated, "page 6", GATE)
        );
        assertEquals(List.of(), findings(root, repeated, "page 5", GATE));
        assertEquals(
            List.of(SourceSaid.pagesElsewhere(this.language, "page 2", PATH, THREE_PAGES)),
            messages(root, repeated, "page 2", GATE)
        );
    }

    @Test
    void leavesAMissingQuoteAndOtherFormatsToTheirOwnRules(@TempDir Path root) {
        assertEquals(List.of(), findings(root, PLAIN, "page 4", "The gate is closed."));
        assertEquals(
            List.of(), located(
                new SourceWorkspace(root, this.language), archived(root, "report.txt", PLAIN.bytes()), "page 4", GATE
            )
        );
    }

    private List<String> messages(Path root, PagedPdf document, String locator, String quote) {
        return findings(root, document, locator, quote).stream().map(Finding::message).toList();
    }

    private List<Finding> findings(Path root, PagedPdf document, String locator, String quote) {
        return located(
            new SourceWorkspace(root, this.language), archived(root, "report.pdf", document.bytes()), locator, quote
        );
    }

    /**
     * Archives a file in a project under a name.
     *
     * @param root  the project
     * @param name  the name the file is archived under
     * @param bytes the bytes of the file
     * @return the archive path of the file
     */
    @SneakyThrows
    static String archived(Path root, String name, byte[] bytes) {
        String archived = ".adocent/resources/sources/" + name;
        Path archive = root.resolve(archived);
        Files.createDirectories(archive.getParent());
        Files.write(archive, bytes);
        return archived;
    }

    /**
     * Runs the rule over a document quoting an archived file with a locator.
     *
     * @param workspace the project and document language
     * @param archived  the archive path of the file
     * @param locator   the locator of the quote
     * @param quote     the quote
     * @return the findings of the rule
     */
    static List<Finding> located(SourceWorkspace workspace, String archived, String locator, String quote) {
        SourceReading reading = workspace.reading(document(archived, locator, quote));
        return new QuoteLocated(new ProjectEvidence(reading.repository())).findings(reading.parsed());
    }

    private static String document(String archived, String locator, String quote) {
        return """
            = Notes

            %s%s: "+%s+".]

            [[sources]]
            == Sources

            . [[report,Annual Report]]_Annual Report_
            [horizontal.source-fields]
            Title:: Annual report
            Type:: Report
            Archived as:: `%s`
            SHA-256:: `+aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa+`
            """.formatted(OPENING, locator, quote, archived);
    }
}
