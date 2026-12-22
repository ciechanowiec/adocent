package eu.ciechanowiec.adocent.rule.source.quote;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.source.entry.SourceWorkspace;
import eu.ciechanowiec.adocent.rule.source.extraction.ArchiveState;
import eu.ciechanowiec.adocent.rule.source.extraction.ReadText;
import eu.ciechanowiec.adocent.rule.source.extraction.RecognitionCache;
import eu.ciechanowiec.adocent.rule.source.recognition.RecognizedText;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import javax.imageio.ImageIO;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Escapes in citation markup that are not characters of the quoted source wording, the spacing that is
 * significant in extracted text and insignificant in recognized text, and the text of a picture
 * read back from the cache of an earlier run and written down for the runs to come.
 */
@ParameterizedClass
@EnumSource(Language.class)
class QuoteEvidenceTest {

    private static final String SENTENCE = "The retention period is 90 calendar days.";

    private static final String UNSPACED = "Theretentionperiod is 90 calendar days.";

    private static final int WIDTH = 1000;

    private static final int HEIGHT = 140;

    private static final int SIZE = 44;

    private static final int LEFT = 30;

    private static final int BASELINE = 95;

    private static final String FORMAT = "png";

    private final Language language;

    QuoteEvidenceTest(Language language) {
        this.language = language;
    }

    @Test
    @SneakyThrows
    void verifiesARecognizedQuoteWhoseSpacingTheRecognizerMightLose(@TempDir Path workspace) {
        Path archive = workspace.resolve(".adocent/resources/sources/source.png");
        Files.createDirectories(archive.getParent());
        ImageIO.write(drawn(), FORMAT, archive.toFile());
        assertEquals(List.of(QuoteOutcome.VERIFIED), outcomes(workspace, "source.png"));
    }

    @Test
    @SneakyThrows
    void readsAPictureBackFromTheCacheOfAnEarlierRun(@TempDir Path workspace) {
        Path archive = workspace.resolve(".adocent/resources/sources/source.png");
        Files.createDirectories(archive.getParent());
        ImageIO.write(drawn(), FORMAT, archive.toFile());
        ReadText read = ReadText.recognized(Optional.of(RecognizedText.kept("Nothing of the kind.")));
        new RecognitionCache(new ProjectRepository(workspace)).remember(ArchiveState.of(archive), read);
        assertEquals(List.of(QuoteOutcome.UNRECOGNIZED), outcomes(workspace, "source.png"));
    }

    @Test
    @SneakyThrows
    void writesDownWhatItRecognizedForTheRunsToCome(@TempDir Path workspace) {
        Path archive = workspace.resolve(".adocent/resources/sources/source.png");
        Files.createDirectories(archive.getParent());
        ImageIO.write(drawn(), FORMAT, archive.toFile());
        List<QuoteOutcome> outcomes = outcomes(workspace, "source.png");
        Optional<ReadText> remembered = new RecognitionCache(new ProjectRepository(workspace))
            .remembered(ArchiveState.of(archive));
        assertEquals(List.of(QuoteOutcome.VERIFIED), outcomes);
        assertTrue(remembered.orElseThrow().text().orElseThrow().contains("retention"));
    }

    @Test
    @SneakyThrows
    void keepsSpacingSignificantInExtractedText(@TempDir Path workspace) {
        Path archive = workspace.resolve(".adocent/resources/sources/source.txt");
        Files.createDirectories(archive.getParent());
        Files.writeString(archive, SENTENCE);
        assertEquals(List.of(QuoteOutcome.MISSING), outcomes(workspace, "source.txt"));
    }

    @Test
    @SneakyThrows
    void searchesEveryQuoteInTheSourceItWasTakenFrom(@TempDir Path workspace) {
        Path archive = workspace.resolve(".adocent/resources/sources");
        Files.createDirectories(archive);
        Files.writeString(archive.resolve("first.txt"), "The first source says one thing.");
        Files.writeString(archive.resolve("second.txt"), "The second source says another.");
        String document = """
            = Notes

            One thing is said.footnote:one[<<first>>, line 1: "+says one thing+".]
            Another is said.footnote:two[<<second>>, line 1: "+says another+".]
            Neither says both.footnote:three[<<first>>, line 1: "+says another+".]

            [[sources]]
            == Sources

            . [[first,First Copy]]_First Copy_
            [horizontal.source-fields]
            Title:: First copy
            Type:: System output
            System:: Test fixture
            Archived as:: `.adocent/resources/sources/first.txt`
            SHA-256:: `+aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa+`

            . [[second,Second Copy]]_Second Copy_
            [horizontal.source-fields]
            Title:: Second copy
            Type:: System output
            System:: Test fixture
            Archived as:: `.adocent/resources/sources/second.txt`
            SHA-256:: `+bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb+`
            """;
        List<QuoteOutcome> outcomes = new QuoteEvidence(new SourceWorkspace(workspace, this.language).reading(document))
            .checks()
            .stream()
            .map(QuoteCheck::outcome)
            .toList();
        assertEquals(List.of(QuoteOutcome.VERIFIED, QuoteOutcome.VERIFIED, QuoteOutcome.MISSING), outcomes);
    }

    private List<QuoteOutcome> outcomes(Path workspace, String archived) {
        String document = """
            = Notes

            The period is stated.footnote:key[<<copy>>, line 1: "+%s+".]

            [[sources]]
            == Sources

            . [[copy,Source Copy]]_Source Copy_
            [horizontal.source-fields]
            Title:: Source copy
            Type:: System output
            System:: Test fixture
            Archived as:: `.adocent/resources/sources/%s`
            SHA-256:: `+aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa+`
            """.formatted(UNSPACED, archived);
        return new QuoteEvidence(new SourceWorkspace(workspace, this.language).reading(document))
            .checks()
            .stream()
            .map(QuoteCheck::outcome)
            .toList();
    }

    private static BufferedImage drawn() {
        BufferedImage canvas = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D brush = canvas.createGraphics();
        brush.setColor(Color.WHITE);
        brush.fillRect(0, 0, WIDTH, HEIGHT);
        brush.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        brush.setColor(Color.BLACK);
        brush.setFont(new Font(Font.SERIF, Font.PLAIN, SIZE));
        brush.drawString(SENTENCE, LEFT, BASELINE);
        brush.dispose();
        return canvas;
    }

    @Test
    @SneakyThrows
    void removesTheFootnoteEscapeFromAQuotedClosingBracket(@TempDir Path workspace) {
        Path archive = workspace.resolve(".adocent/resources/sources/source.txt");
        Files.createDirectories(archive.getParent());
        Files.writeString(archive, "array['key']");
        String document = """
            = Notes

            The array carries a key.footnote:key[<<copy>>, line 1: "+array['key'\\]+".]

            [[sources]]
            == Sources

            . [[copy,Source Copy]]_Source Copy_
            [horizontal.source-fields]
            Title:: Source copy
            Type:: System output
            System:: Test fixture
            Archived as:: `.adocent/resources/sources/source.txt`
            SHA-256:: `+aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa+`
            """;
        List<QuoteOutcome> outcomes = new QuoteEvidence(new SourceWorkspace(workspace, this.language).reading(document))
            .checks()
            .stream()
            .map(QuoteCheck::outcome)
            .toList();
        assertEquals(List.of(QuoteOutcome.VERIFIED), outcomes);
    }
}
