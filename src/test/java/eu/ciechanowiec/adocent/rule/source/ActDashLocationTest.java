package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.CodePointText;
import eu.ciechanowiec.adocent.rule.source.entry.SourceReading;
import eu.ciechanowiec.adocent.rule.source.entry.SourceWorkspace;
import eu.ciechanowiec.adocent.rule.source.pdf.PdfObjects;
import eu.ciechanowiec.adocent.rule.source.quote.QuoteCheck;
import eu.ciechanowiec.adocent.rule.source.quote.QuoteEvidence;
import eu.ciechanowiec.adocent.rule.source.quote.QuoteOutcome;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.converter.ConvertWith;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Native dash punctuation separates statutory items without changing their quoted characters.
 */
@ParameterizedClass
@CsvSource(
    delimiter = '|', value = {
        "ENGLISH|Polish legal act", "POLISH|Polish legal act",
        "ENGLISH|European Union legal act", "POLISH|European Union legal act"
    }
)
class ActDashLocationTest {

    private static final String FIRST = "art. 1 ust. 1 tiret pierwsze";

    private static final String SECOND = "art. 1 ust. 1 tiret drugie";

    private static final String PDF = "pdf";

    private final Language language;

    private final String type;

    ActDashLocationTest(Language language, String type) {
        this.language = language;
        this.type = type;
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', value = {
            "html|-|[U+2013]", "docx|-|[U+2013]", "pdf|-|[U+2013]",
            "html|[U+2013]|[U+2014]", "docx|[U+2013]|[U+2014]", "pdf|[U+2013]|[U+2014]",
            "html|[U+2014]|-", "docx|[U+2014]|-", "pdf|[U+2014]|-"
        }
    )
    void keepsMixedDashItemsInTheirOwnScopes(
        String suffix, @ConvertWith(CodePointText.class) String first,
        @ConvertWith(CodePointText.class) String second, @TempDir Path root
    ) {
        String source = "Art. 1. 1. Entries:\n" + first + " " + this.first() + "\n\t" + second + " " + this.second();
        String path = archived(root, suffix, source);
        assertEquals(List.of(), this.assertQuoteFaults(root, path, SECOND, this.second()));
        List<String> wrong = this.assertQuoteFaults(root, path, FIRST, this.second());
        assertEquals(1, wrong.size());
        assertTrue(wrong.getFirst().contains("but in " + SECOND), wrong.toString());
        assertEquals(List.of(), this.assertQuoteFaults(root, path, FIRST, this.first()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"html", "docx", PDF})
    void recognizesTypographicMarkersOnTheirOwnLines(String suffix, @TempDir Path root) {
        String source = "Art. 1. 1. Entries:\n" + CodePointText.decoded("[U+2013]") + "\n" + this.first()
            + "\n" + CodePointText.decoded("[U+2014]") + "\n" + this.second();
        String path = archived(root, suffix, source);
        assertEquals(List.of(), this.assertQuoteFaults(root, path, SECOND, this.second()));
        assertEquals(1, this.assertQuoteFaults(root, path, FIRST, this.second()).size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"html", "docx", PDF})
    void preservesInlineDashesWithoutOpeningAnItem(String suffix, @TempDir Path root) {
        String quote = this.first() + " " + CodePointText.decoded("[U+2013]") + " " + this.second();
        String path = archived(root, suffix, "Art. 1. 1. Entries:\n- " + quote);
        assertEquals(List.of(), this.assertQuoteFaults(root, path, FIRST, quote));
        assertEquals(1, this.assertQuoteFaults(root, path, SECOND, this.second()).size());
    }

    private String first() {
        return this.language == Language.POLISH ? "Pierwszy punkt." : "First entry.";
    }

    private String second() {
        return this.language == Language.POLISH ? "Drugi punkt." : "Second entry.";
    }

    private static String archived(Path root, String suffix, String source) {
        byte[] bytes = PDF.equals(suffix) ? pdf(source) : new ActArchive(List.of(source.lines().toList())).bytes(
            suffix
        );
        return QuoteLocatedPdfTest.archived(root, "act." + suffix, bytes);
    }

    private List<String> assertQuoteFaults(Path root, String path, String locator, String quote) {
        SourceReading reading = new SourceWorkspace(root, this.language).reading(
            """
                = Notes

                A provision applies.footnote:[<<act>>, %s: "+%s+".]

                [[sources]]
                == Sources

                . [[act,Act]]_Act_
                [horizontal.source-fields]
                Type:: %s
                Archived as:: `%s`
                """.formatted(locator, quote, this.type, path)
        );
        List<QuoteCheck> checks = new QuoteEvidence(reading).checks();
        assertEquals(List.of(QuoteOutcome.VERIFIED), checks.stream().map(QuoteCheck::outcome).toList());
        return checks.stream().flatMap(check -> check.fault().stream()).map(
            fault -> fault.message().in(Language.ENGLISH)
        ).toList();
    }

    private static byte[] pdf(String source) {
        String content = "BT /F1 12 Tf 72 720 Td 16 TL " + source.lines().map(ActDashLocationTest::pdfLine)
            .map("(%s) Tj T* "::formatted).collect(Collectors.joining()) + "ET\n";
        return new PdfObjects(
            List.of(
                "<< /Type /Catalog /Pages 2 0 R >>",
                "<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
                "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Resources << /Font "
                    + "<< /F1 5 0 R >> >> /Contents 4 0 R >>",
                "<< /Length " + content.length() + " >>\nstream\n" + content + "endstream",
                "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>"
            )
        ).bytes();
    }

    private static String pdfLine(String line) {
        return line.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)").replace('\t', ' ')
            .replace(CodePointText.decoded("[U+2013]"), "\\226")
            .replace(CodePointText.decoded("[U+2014]"), "\\227");
    }
}
