package eu.ciechanowiec.adocent.cli.citation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.ExitCode;
import eu.ciechanowiec.adocent.cli.Outcome;
import eu.ciechanowiec.adocent.cli.project.ArchivedSourceProject;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import eu.ciechanowiec.adocent.cli.project.SourceNotation;
import eu.ciechanowiec.adocent.host.GitCommand;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import javax.imageio.ImageIO;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

class RecognitionRetirementCommandTest {

    private static final String INCLUDED = "bibliography/entry.adoc";

    private static final String OLD = "The gate is open.";

    private static final String QUOTE = "The retention period is 90 calendar days.";

    private static final int LINE = 47;

    private static final int ENGLISH_COLUMN = 56;

    private static final int POLISH_COLUMN = 65;

    private static final int WIDTH = 1000;

    private static final int HEIGHT = 140;

    private static final int SIZE = 44;

    private static final int LEFT = 30;

    private static final int BASELINE = 95;

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @SneakyThrows
    void retainsDefaultImageRecognitionAndWarnsAboutAnAbsentQuote(String language, @TempDir Path root) {
        CommandRun run = ArchivedSourceProject.prepared(root, language);
        String control = preparedImage(root, language);
        Path input = root.resolve(INCLUDED);
        assertEquals(List.of(), LintAnswer.findings(run, language));
        String mutated = control.replace("90 calendar days", "20 calendar days").replace("90 dni", "20 dni");
        Files.writeString(input, mutated);
        Outcome outcome = run.perform("lint", ArchivedSourceProject.document(language), "--json");
        assertEquals(ExitCode.COMPLETED, outcome.code(), outcome.output() + outcome.diagnostics());
        assertEquals("", outcome.diagnostics());
        List<JsonNode> findings = LintAnswer.findings(outcome.output()).valueStream()
            .toList();
        assertEquals(
            List.of("Source.QuoteOcr"),
            findings.stream().map(finding -> finding.get("rule").asString()).toList(),
            findings.toString()
        );
        assertEquals(INCLUDED, findings.getFirst().get("path").asString());
        assertEquals("warning", findings.getFirst().get("severity").asString());
        assertEquals(LINE, findings.getFirst().get("line").asInt());
        assertEquals("en".equals(language) ? ENGLISH_COLUMN : POLISH_COLUMN, findings.getFirst().get("column").asInt());
        Files.writeString(input, control);
        assertEquals(List.of(), LintAnswer.findings(run, language));
    }

    @SneakyThrows
    private static String preparedImage(Path root, String language) {
        Path image = root.resolve(".adocent/resources/sources/record.png");
        drawn(image);
        String digest = HexFormat.of().formatHex(
            MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(image))
        );
        Path input = root.resolve(INCLUDED);
        String original = new SourceNotation("en").fields(new SourceNotation("en").citation(Files.readString(input)));
        String control = original.replace("Type:: Report", "Type:: Image\nDepicts:: The retention statement")
            .replace("record.txt", "record.png").replaceAll("(?m)^SHA-256::.*$", "SHA-256:: `+" + digest + "+`")
            .replace("line 1:", "image:").replace(OLD, QUOTE)
            .replace("Brama jest otwarta.", "Okres przechowywania wynosi 90 dni kalendarzowych.");
        String localized = new SourceNotation(language).fields(control);
        Files.writeString(input, localized);
        GitCommand git = new GitCommand(root);
        git.said("add", ".");
        git.said("commit", "-q", "-m", "Record image evidence");
        return localized;
    }

    @SneakyThrows
    private static void drawn(Path target) {
        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D brush = image.createGraphics();
        brush.setColor(Color.WHITE);
        brush.fillRect(0, 0, WIDTH, HEIGHT);
        brush.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        brush.setColor(Color.BLACK);
        brush.setFont(new Font(Font.SERIF, Font.PLAIN, SIZE));
        brush.drawString(QUOTE, LEFT, BASELINE);
        brush.dispose();
        ImageIO.write(image, "png", target.toFile());
    }
}
