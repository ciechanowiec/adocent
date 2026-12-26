package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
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
import org.junit.jupiter.params.provider.EnumSource;

/**
 * A quote typed with letters and ordinary spaces is found in a source that writes the same wording with a
 * ligature, a soft hyphen or a no-break space, and in Chinese or Japanese text that a line break divides,
 * while a superscript and the spaces of Korean still count.
 *
 * <p>The sources are plain text files, read line by line, so a line locator is measured against the same
 * reading. The characters a source file writes no escape for are built from their code points.
 */
@ParameterizedClass
@EnumSource(Language.class)
class QuoteFoldingTest {

    private static final String PATH = ".adocent/resources/sources/record.txt";

    private static final String NO_BREAK = Character.toString(0x00A0);

    private static final String NARROW_NO_BREAK = Character.toString(0x202F);

    private static final String SOFT_HYPHEN = Character.toString(0x00AD);

    private static final String FI = Character.toString(0xFB01);

    private static final String SQUARED = Character.toString(0x00B2);

    @TempDir
    private Path root;

    private final Language language;

    QuoteFoldingTest(Language language) {
        this.language = language;
    }

    @Test
    void findsAndLocatesAQuoteOfWordingSeparatedByNoBreakSpaces() {
        String source = this.text(
            "The site lies 10" + NARROW_NO_BREAK + "km" + NO_BREAK + "away.",
            "Teren leży w" + NO_BREAK + "odległości 10" + NARROW_NO_BREAK + "km."
        );
        String quote = this.text("The site lies 10 km away.", "Teren leży w odległości 10 km.");
        assertEquals(List.of(QuoteOutcome.VERIFIED), this.outcomes(source, "line 1", quote));
        assertEquals(List.of(), this.located(source, "line 1", quote));
    }

    @Test
    void findsAQuoteOfAWordHoldingASoftHyphen() {
        String source = this.text(
            "The board regu" + SOFT_HYPHEN + "lates the gate.", "Komisja przed" + SOFT_HYPHEN + "stawia raport."
        );
        String quote = this.text("The board regulates the gate.", "Komisja przedstawia raport.");
        assertEquals(List.of(QuoteOutcome.VERIFIED), this.outcomes(source, "line 1", quote));
    }

    @Test
    void findsAQuoteOfAWordWrittenWithALigature() {
        String source = this.text("The " + FI + "nal report is ready.", "Raport " + FI + "nalny jest gotowy.");
        String quote = this.text("The final report is ready.", "Raport finalny jest gotowy.");
        assertEquals(List.of(QuoteOutcome.VERIFIED), this.outcomes(source, "line 1", quote));
    }

    @Test
    void findsAndLocatesChineseAndJapaneseTextThatALineBreakDivides() {
        assertEquals(List.of(QuoteOutcome.VERIFIED), this.outcomes("汉字是\n中国的文字。", "lines 1-2", "汉字是中国的文字。"));
        assertEquals(List.of(), this.located("汉字是\n中国的文字。", "lines 1-2", "汉字是中国的文字。"));
        assertEquals(
            List.of(QuoteOutcome.VERIFIED), this.outcomes("ひらがなは\n日本語の文字です。", "lines 1-2", "ひらがなは日本語の文字です。")
        );
    }

    @Test
    void keepsTheSpaceKoreanWritesBetweenWords() {
        String source = "한글은\n소리글자이다.";
        assertEquals(List.of(QuoteOutcome.VERIFIED), this.outcomes(source, "lines 1-2", "한글은 소리글자이다."));
        assertEquals(List.of(QuoteOutcome.MISSING), this.outcomes(source, "lines 1-2", "한글은소리글자이다."));
    }

    @Test
    void stillTellsASuperscriptFromADigitOnTheBaseline() {
        String source = this.text("See art. 21" + SQUARED + " of the act.", "Zob. art. 21" + SQUARED + " ustawy.");
        assertEquals(
            List.of(QuoteOutcome.MISSING),
            this.outcomes(source, "line 1", this.text("See art. 212 of the act.", "Zob. art. 212 ustawy."))
        );
        assertEquals(
            List.of(QuoteOutcome.VERIFIED),
            this.outcomes(source, "line 1", this.text("See art. 21^2^ of the act.", "Zob. art. 21^2^ ustawy."))
        );
    }

    private String text(String english, String polish) {
        return this.language == Language.ENGLISH ? english : polish;
    }

    private List<QuoteOutcome> outcomes(String source, String locator, String quote) {
        return new QuoteEvidence(this.reading(source, locator, quote)).checks().stream().map(QuoteCheck::outcome)
            .toList();
    }

    private List<Finding> located(String source, String locator, String quote) {
        SourceReading reading = this.reading(source, locator, quote);
        return new QuoteLocated(new ProjectEvidence(reading.repository())).findings(reading.parsed());
    }

    @SneakyThrows
    private SourceReading reading(String source, String locator, String quote) {
        Path archive = this.root.resolve(PATH);
        Files.createDirectories(archive.getParent());
        Files.writeString(archive, source + "\n");
        return new SourceWorkspace(this.root, this.language).reading(
            """
                = Notes

                The record says so.footnote:record[<<record>>, %s: "+%s+".]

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
