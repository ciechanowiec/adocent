package eu.ciechanowiec.adocent.rule.source.quote;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.source.entry.SourceReading;
import eu.ciechanowiec.adocent.rule.source.entry.SourceWorkspace;
import eu.ciechanowiec.adocent.rule.source.pdf.RaisedPdf;
import eu.ciechanowiec.adocent.rule.source.search.SuperscriptText;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Raised statutory unit numbers remain distinct from baseline digits in both document languages.
 */
@ParameterizedClass
@EnumSource(Language.class)
class QuoteSuperscriptTest {

    private static final String PDF = "pdf";

    private static final String DOCX = "docx";

    private static final String CONTENT = "Art. 21^1^. Art. 21^2^. Raised provision. Art. 212. Ordinary provision. "
        + "§ 1^1^. word^9^ next. Art. 300^16^. Art. 61^a^.";

    private final Language language;

    QuoteSuperscriptTest(Language language) {
        this.language = language;
    }

    @ParameterizedTest
    @CsvSource(
        {
            "Art. 21^1^.,VERIFIED", "Art. 21¹.,VERIFIED", "Art. 211.,MISSING", "Art. 212.,VERIFIED",
            "Art. 21^3^.,MISSING", "§ 1^1^.,VERIFIED", "§ 11.,MISSING", "word^9^,VERIFIED",
            "word9,MISSING", "9,MISSING", "^9^,VERIFIED", "Art. 300^16^.,VERIFIED",
            "Art. 300¹⁶.,VERIFIED", "Art. 30016.,MISSING", "Art. 61^a^.,VERIFIED", "art. 21^1^.,MISSING",
            "Art. 21^2^. Raised provision.,VERIFIED", "Art. 212. Raised provision.,MISSING",
            "Art. 212. Ordinary provision.,VERIFIED", "Art. 21^2^. Ordinary provision.,MISSING"
        }
    )
    void comparesRaisedAndOrdinaryNumbersAcrossArchiveFormats(String quote, QuoteOutcome expected, @TempDir Path root) {
        for (String suffix : List.of("pdf", "docx", "html", "txt")) {
            Path file = archive(root, suffix);
            assertEquals(List.of(expected), this.outcomes(root, file, quote), suffix + ": " + quote);
        }
    }

    @Test
    void keepsSmallBaselineDigitsOrdinary(@TempDir Path root) {
        Path file = archive(root, "pdf");
        assertEquals(List.of(QuoteOutcome.VERIFIED), this.outcomes(root, file, "Art. 512."));
        assertEquals(List.of(QuoteOutcome.MISSING), this.outcomes(root, file, "Art. 51^2^."));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "1", "2", "3", "4", "5", "6", "7", "8", "9", "a", "z"})
    @SneakyThrows
    void doesNotMatchSuperscriptsAgainstLiteralComparisonCharacters(String character, @TempDir Path root) {
        Path file = archive(root, "txt");
        Files.writeString(file, SuperscriptText.comparable("^" + character + "^"));
        assertEquals(List.of(QuoteOutcome.MISSING), this.outcomes(root, file, "^" + character + "^"));
    }

    @ParameterizedTest
    @CsvSource(
        {
            "$response = fetch($url);,VERIFIED", "/^Options/,VERIFIED", "$response = drop($url);,MISSING",
            "/^Require/,VERIFIED"
        }
    )
    @SneakyThrows
    void findsQuotesBetweenTheCaretsOfDistantExpressions(String quote, QuoteOutcome expected, @TempDir Path root) {
        Path file = archive(root, "php");
        Files.writeString(
            file, """
                <?php
                $allowed = preg_match('/^Options/', $rules);

                $response = fetch($url);

                return preg_match('/^Require/', $rules);
                """
        );
        assertEquals(List.of(expected), this.outcomes(root, file, quote));
    }

    @Test
    void locatesAUnicodeSuperscriptOnThePageItActuallyOccupies(@TempDir Path root) {
        Path file = archive(root, "pdf");
        SourceReading reading = new SourceWorkspace(root, this.language).reading(document(file, "Art. 21¹."));
        List<QuoteCheck> checks = new QuoteEvidence(reading).checks();
        assertEquals(List.of(QuoteOutcome.VERIFIED), checks.stream().map(QuoteCheck::outcome).toList());
        assertFalse(checks.getFirst().fault().isPresent());
    }

    private List<QuoteOutcome> outcomes(Path root, Path file, String quote) {
        SourceReading reading = new SourceWorkspace(root, this.language).reading(document(file, quote));
        return new QuoteEvidence(reading).checks().stream().map(QuoteCheck::outcome).toList();
    }

    private static String document(Path file, String quote) {
        return """
            = Notes

            A provision applies.footnote:[<<act>>, page 1: "+%s+".]

            [[sources]]
            == Sources

            . [[act,Act]]_Act_
            [horizontal.source-fields]
            Type:: Legal source
            Archived as:: `.adocent/resources/sources/%s`
            """.formatted(quote, file.getFileName());
    }

    @SneakyThrows
    private static Path archive(Path root, String suffix) {
        Path file = root.resolve(".adocent/resources/sources/act." + suffix);
        Files.createDirectories(file.getParent());
        if (PDF.equals(suffix)) {
            Files.write(file, RaisedPdf.bytes());
        } else if (DOCX.equals(suffix)) {
            word(file);
        } else {
            Files.writeString(file, plain(suffix));
        }
        return file;
    }

    private static String plain(String suffix) {
        return "html".equals(suffix)
            ? "<p>" + CONTENT.replaceAll("\\^([^\\^]+)\\^", "<sup>$1</sup>") + "</p>" : CONTENT;
    }

    @SneakyThrows
    private static void word(Path file) {
        String body = CONTENT.replaceAll(
            "\\^([^\\^]+)\\^",
            "</w:t></w:r><w:r><w:rPr><w:vertAlign w:val=\"superscript\"/></w:rPr><w:t>$1</w:t></w:r><w:r><w:t>"
        );
        String part = "<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\">"
            + "<w:body><w:p><w:r><w:t>" + body + "</w:t></w:r></w:p></w:body></w:document>";
        try (
            OutputStream output = Files.newOutputStream(file);
            ZipOutputStream archive = new ZipOutputStream(output)
        ) {
            archive.putNextEntry(new ZipEntry("word/document.xml"));
            archive.write(part.getBytes(StandardCharsets.UTF_8));
            archive.closeEntry();
        }
    }
}
