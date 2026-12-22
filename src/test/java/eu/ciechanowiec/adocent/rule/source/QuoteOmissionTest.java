package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.SourceLocatorMessage;
import eu.ciechanowiec.adocent.facts.message.SourceMessage;
import eu.ciechanowiec.adocent.rule.source.entry.SourceReading;
import eu.ciechanowiec.adocent.rule.source.entry.SourceWorkspace;
import eu.ciechanowiec.adocent.rule.source.quote.QuoteCheck;
import eu.ciechanowiec.adocent.rule.source.quote.QuoteEvidence;
import eu.ciechanowiec.adocent.rule.source.quote.QuoteOutcome;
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

/**
 * A quote that leaves source wording out marks each omission with {@code [...]}, and a quote the source
 * carries only once another mark is read as an omission is reported with that marker named.
 */
@ParameterizedClass
@EnumSource(Language.class)
class QuoteOmissionTest {

    private static final String PATH = ".adocent/resources/sources/record.txt";

    private static final String LINE = "line 2";

    private static final String ENGLISH = """
        The retention period is 90 calendar days.
        Records are retained for 90 calendar days and then destroyed under the storage policy.
        The marker (...) replaces a name, and the marker [...] replaces a date.
        """;

    private static final String POLISH = """
        Okres przechowywania wynosi 90 dni kalendarzowych.
        Dokumenty przechowuje się przez 90 dni kalendarzowych, a następnie niszczy zgodnie z zasadami.
        Znacznik (...) zastępuje nazwisko, a znacznik [...] zastępuje datę.
        """;

    private static final String ELLIPSIS = Character.toString(0x2026);

    @TempDir
    private Path root;

    private final Language language;

    QuoteOmissionTest(Language language) {
        this.language = language;
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        textBlock = """
            line 2|Records are retained [...] and then destroyed|Dokumenty przechowuje się [...] a następnie niszczy
            line 2|retained [...] 90 [...] destroyed|przechowuje [...] 90 [...] niszczy
            line 3|the marker [...] replaces a date.|znacznik [...] zastępuje datę.
            line 2|Records are retained [...\\] and then destroyed|Dokumenty przechowuje się [...\\] a następnie niszczy
            line 2|[...\\] and then destroyed under the storage|[...\\] a następnie niszczy zgodnie z zasadami.
            line 2|Records are retained for 90 calendar days [...\\]|Dokumenty przechowuje się przez 90 dni [...\\]
            line 2|retained [...\\] 90 [...\\] destroyed|przechowuje [...\\] 90 [...\\] niszczy
            lines 1-2|The retention period [...\\] Records are|Okres przechowywania [...\\] Dokumenty przechowuje
            line 3|The marker (...) replaces a name|Znacznik (...) zastępuje nazwisko
            line 3|the marker [...\\] replaces a date.|znacznik [...\\] zastępuje datę.
            line 3|The marker [...\\] replaces a date.|Znacznik [...\\] zastępuje datę.
            """
    )
    void verifiesTheKeptPassagesInOrderWithinTheLocatedLines(String locator, String english, String polish) {
        assertEquals(List.of(QuoteOutcome.VERIFIED), this.outcomes(locator, this.text(english, polish)));
        assertEquals(List.of(), this.located(locator, this.text(english, polish)));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            ...|Records are retained ... and then destroyed|Dokumenty przechowuje się ... a następnie niszczy
            (...)|Records are retained (...) and then destroyed|Dokumenty przechowuje się (...) a następnie niszczy
            ...|Records are retained for 90 calendar days...|Dokumenty przechowuje się przez 90 dni...
            ...|...and then destroyed|...a następnie niszczy
            ...|retained [...\\] 90 ... destroyed|przechowuje [...\\] 90 ... niszczy
            """
    )
    void namesTheOneMarkerWhereAnotherMarksTheOmission(String mark, String english, String polish) {
        String quote = this.text(english, polish);
        assertEquals(List.of(QuoteOutcome.MISMARKED), this.outcomes(LINE, quote));
        assertEquals(List.of(this.message(mark)), this.found(quote));
    }

    @Test
    void neverAsksForABackslashThatThePassthroughWouldPrint() {
        List<String> messages = this.found(
            this.text(
                "Records are retained ... and then destroyed", "Dokumenty przechowuje się ... a następnie niszczy"
            )
        );
        assertEquals(1, messages.size());
        assertTrue(messages.getFirst().contains("'[...]'"), messages.getFirst());
        assertFalse(messages.getFirst().contains("\\"), messages.getFirst());
    }

    @Test
    void namesTheOneMarkerWhereTheSingleCharacterEllipsisMarksTheOmission() {
        String passage = this.text("Records are retained", "Dokumenty przechowuje się");
        String rest = this.text("and then destroyed", "a następnie niszczy");
        for (String mark : List.of(ELLIPSIS, "(" + ELLIPSIS + ")", "[" + ELLIPSIS + "\\]")) {
            String quote = passage + " " + mark + " " + rest;
            assertEquals(List.of(this.message(mark.replace("\\", ""))), this.found(quote), quote);
        }
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            Records are retained [...\\] and then archived|Dokumenty przechowuje się [...\\] a następnie archiwizuje
            and then destroyed [...\\] Records are retained|a następnie niszczy [...\\] Dokumenty przechowuje się
            Records are retained ... and then archived|Dokumenty przechowuje się ... a następnie archiwizuje
            Records are kept [...\\] and then destroyed|Dokumenty trzyma się [...\\] a następnie niszczy
            """
    )
    void reportsAQuoteWhosePassagesTheSourceDoesNotCarryInOrder(String english, String polish) {
        String quote = this.text(english, polish);
        assertEquals(List.of(QuoteOutcome.MISSING), this.outcomes(LINE, quote));
        assertEquals(
            List.of(
                SourceSaid.said(this.language, SourceMessage.QUOTE_MISSING, PATH)
            ),
            this.found(quote)
        );
    }

    @Test
    void asksTheLocatorToCoverEveryKeptPassage() {
        String quote = this.text(
            "The retention period [...\\] Records are retained", "Okres przechowywania [...\\] Dokumenty przechowuje"
        );
        assertEquals(List.of(QuoteOutcome.VERIFIED), this.outcomes(LINE, quote));
        assertEquals(
            List.of(
                SourceSaid.said(
                    this.language, SourceLocatorMessage.LINES_ELSEWHERE, "line 2", PATH, SourceSaid.lines("1")
                )
            ),
            this.located(LINE, quote).stream().map(Finding::message).toList()
        );
    }

    private String message(String mark) {
        return SourceSaid.said(this.language, SourceMessage.QUOTE_MISMARKED, PATH, mark);
    }

    private String text(String english, String polish) {
        return this.language == Language.ENGLISH ? english : polish;
    }

    private List<QuoteOutcome> outcomes(String locator, String quote) {
        return new QuoteEvidence(this.reading(locator, quote)).checks().stream().map(QuoteCheck::outcome).toList();
    }

    private List<String> found(String quote) {
        SourceReading reading = this.reading(LINE, quote);
        return new QuoteFound(new ProjectEvidence(reading.repository())).findings(reading.parsed()).stream()
            .map(Finding::message).toList();
    }

    private List<Finding> located(String locator, String quote) {
        SourceReading reading = this.reading(locator, quote);
        return new QuoteLocated(new ProjectEvidence(reading.repository())).findings(reading.parsed());
    }

    @SneakyThrows
    private SourceReading reading(String locator, String quote) {
        Path archive = this.root.resolve(PATH);
        Files.createDirectories(archive.getParent());
        Files.writeString(archive, this.text(ENGLISH, POLISH));
        return new SourceWorkspace(this.root, this.language).reading(
            """
                = Notes

                The records are destroyed.footnote:record[<<record>>, %s: "+%s+".]

                [[sources]]
                == Sources

                . [[record,Record Copy]]_Record Copy_
                [horizontal.source-fields]
                Title:: Record copy
                Type:: System output
                System:: Test fixture
                Archived as:: `%s`
                SHA-256:: `+aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa+`
                """.formatted(locator, quote, PATH)
        );
    }
}
