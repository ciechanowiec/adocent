package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.source.entry.SourceReading;
import eu.ciechanowiec.adocent.rule.source.entry.SourceWorkspace;
import eu.ciechanowiec.adocent.rule.source.pdf.PagedPdf;
import eu.ciechanowiec.adocent.rule.source.quote.QuoteCheck;
import eu.ciechanowiec.adocent.rule.source.quote.QuoteEvidence;
import eu.ciechanowiec.adocent.rule.source.quote.QuoteOutcome;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * A quote of a word an archived PDF divides at the end of a line is found and located, while a division
 * across pages and a compound divided at its own hyphen without repeating it still read as they were set.
 *
 * <p>The documents are written from ASCII, so the Polish wording keeps to words without diacritics.
 */
@ParameterizedClass
@EnumSource(Language.class)
class QuoteHyphenationTest {

    private static final String PATH = ".adocent/resources/sources/report.pdf";

    private static final String PAGE = "page 2";

    private static final String ENGLISH = "The commission presents the annual report.";

    private static final String POLISH = "Komisja przedstawia raport roczny.";

    private final Language language;

    QuoteHyphenationTest(Language language) {
        this.language = language;
    }

    @Test
    void findsAndLocatesAWordDividedAtTheEndOfALine(@TempDir Path root) {
        PagedPdf report = new PagedPdf(
            List.of(
                List.of("Annual Report"),
                List.of(
                    this.text("The commission pre-", "Komisja przed-"),
                    this.text("sents the annual report.", "stawia raport roczny.")
                )
            ),
            false
        );
        assertEquals(List.of(QuoteOutcome.VERIFIED), this.outcomes(root, report, PAGE, this.text(ENGLISH, POLISH)));
        assertEquals(List.of(), this.located(root, report, this.text(ENGLISH, POLISH)));
    }

    @Test
    void leavesAWordDividedAcrossPagesUnjoined(@TempDir Path root) {
        PagedPdf report = new PagedPdf(
            List.of(
                List.of(this.text("The commission pre-", "Komisja przed-")),
                List.of(this.text("sents the annual report.", "stawia raport roczny."))
            ),
            false
        );
        assertEquals(
            List.of(QuoteOutcome.MISSING), this.outcomes(root, report, "pages 1-2", this.text(ENGLISH, POLISH))
        );
    }

    @Test
    void keepsTheHyphenOfACompoundWhoseNextLineRepeatsIt(@TempDir Path root) {
        PagedPdf report = new PagedPdf(
            List.of(
                List.of(
                    this.text("The survey is socio-", "Badanie ma charakter spoleczno-"),
                    this.text("-economic in scope.", "-gospodarczy.")
                )
            ),
            false
        );
        String quote = this.text(
            "The survey is socio-economic in scope.", "Badanie ma charakter spoleczno-gospodarczy."
        );
        assertEquals(List.of(QuoteOutcome.VERIFIED), this.outcomes(root, report, "page 1", quote));
    }

    /*
     * A compound divided at its own hyphen without the hyphen repeated reads as one word, which the joining
     * cannot tell apart from a divided word, so a quote writing the compound is not found.
     */
    @Test
    void missesACompoundDividedAtItsOwnHyphenWithoutRepeatingIt(@TempDir Path root) {
        PagedPdf report = new PagedPdf(
            List.of(
                List.of(
                    this.text("The flag is red-", "Flaga jest bialo-"),
                    this.text("white.", "czerwona.")
                )
            ),
            false
        );
        String quote = this.text("The flag is red-white.", "Flaga jest bialo-czerwona.");
        assertEquals(List.of(QuoteOutcome.MISSING), this.outcomes(root, report, "page 1", quote));
    }

    @Test
    void findsAQuoteKeepingASuspendedHyphenAtTheEndOfALine(@TempDir Path root) {
        PagedPdf report = new PagedPdf(
            List.of(
                List.of(this.text("The rates are pre-", "Umowy sa dwu-"), this.text("and post-war.", "i trzyletnie."))
            ),
            false
        );
        String quote = this.text("The rates are pre- and post-war.", "Umowy sa dwu- i trzyletnie.");
        assertEquals(List.of(QuoteOutcome.VERIFIED), this.outcomes(root, report, "page 1", quote));
    }

    @Test
    void locatesAQuoteOfADividedWordInTheUnitOfAnAct(@TempDir Path root) {
        List<QuoteCheck> checks = this.actChecks(root, "pdf", ENGLISH);
        assertEquals(List.of(QuoteOutcome.VERIFIED), checks.stream().map(QuoteCheck::outcome).toList());
        assertEquals(List.of(), checks.stream().flatMap(check -> check.fault().stream()).toList());
    }

    /*
     * A word processor lays out no lines of its own, so an act it holds is searched as it was written, and
     * the unit check reads the act the same way the whole-file search does.
     */
    @Test
    void searchesAnActFromAWordProcessorAsItWasWritten(@TempDir Path root) {
        assertEquals(
            List.of(QuoteOutcome.MISSING),
            this.actChecks(root, "docx", ENGLISH).stream().map(QuoteCheck::outcome).toList()
        );
        List<QuoteCheck> written = this.actChecks(root, "docx", "The commission pre- sents the annual report.");
        assertEquals(List.of(QuoteOutcome.VERIFIED), written.stream().map(QuoteCheck::outcome).toList());
        assertEquals(List.of(), written.stream().flatMap(check -> check.fault().stream()).toList());
    }

    private List<QuoteCheck> actChecks(Path root, String suffix, String quote) {
        ActArchive act = new ActArchive(
            List.of(List.of("Act", "Art. 1. The commission pre-", "sents the annual report.", "Art. 2. Other wording."))
        );
        String path = QuoteLocatedPdfTest.archived(root, "act." + suffix, act.bytes(suffix));
        return new QuoteEvidence(
            new SourceWorkspace(root, this.language).reading(
                """
                    = Notes

                    A provision applies.footnote:[<<act>>, art. 1: "+%s+".]

                    [[sources]]
                    == Sources

                    . [[act,Act]]_Act_
                    [horizontal.source-fields]
                    Type:: Polish legal act
                    Archived as:: `%s`
                    """.formatted(quote, path)
            )
        ).checks();
    }

    private String text(String english, String polish) {
        return this.language == Language.ENGLISH ? english : polish;
    }

    private List<QuoteOutcome> outcomes(Path root, PagedPdf report, String locator, String quote) {
        return new QuoteEvidence(this.reading(root, report, locator, quote)).checks().stream()
            .map(QuoteCheck::outcome).toList();
    }

    private List<?> located(Path root, PagedPdf report, String quote) {
        SourceReading reading = this.reading(root, report, PAGE, quote);
        return new QuoteLocated(new ProjectEvidence(reading.repository())).findings(reading.parsed());
    }

    private SourceReading reading(Path root, PagedPdf report, String locator, String quote) {
        QuoteLocatedPdfTest.archived(root, "report.pdf", report.bytes());
        return new SourceWorkspace(root, this.language).reading(
            """
                = Notes

                The report is presented.footnote:report[<<report>>, %s: "+%s+".]

                [[sources]]
                == Sources

                . [[report,Report Copy]]_Report Copy_
                [horizontal.source-fields]
                Title:: Report copy
                Type:: System output
                System:: Test fixture
                Archived as:: `%s`
                SHA-256:: `+aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa+`
                """.formatted(locator, quote, PATH)
        );
    }
}
