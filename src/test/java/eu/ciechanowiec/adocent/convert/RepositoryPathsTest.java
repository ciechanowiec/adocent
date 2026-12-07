package eu.ciechanowiec.adocent.convert;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.rule.ProjectRuleSet;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import javax.imageio.ImageIO;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * A path a converter resolves is held to the project repository where the converter resolves it, so
 * nothing the document does after its header and nothing it builds out of attribute references takes
 * a conversion outside the repository.
 *
 * <p>Each refused document passes the check made ahead of the conversion, because what it reaches
 * outside the repository is only known once the converter resolves it. {@code OUTSIDE} stands for a
 * directory outside the repository that holds an image named {@code picture.png}, and {@code ~}
 * stands for a line break.
 */
class RepositoryPathsTest {

    private static final String OUTSIDE = "OUTSIDE";

    private static final String REFUSAL = "Project path safety rejected";

    /*
     * The line break of a case, which a parameter is written without.
     */
    private static final String LINE = "~";

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "HTML|:data-uri:~~== Body~~:imagesdir: OUTSIDE~~image::picture.png[A picture]",
            "HTML|:data-uri:~:icons:~:target: OUTSIDE/picture~~== Body~~The icon:{target}[] is drawn.",
            "PDF|~== Body~~:back-cover-image: OUTSIDE/picture.png~~Text."
        }
    )
    void refusesWhatTheConverterWouldResolveOutsideTheRepository(
        OutputFormat format, String header, @TempDir Path root, @TempDir Path outside
    ) {
        RuntimeException refusal = assertThrows(
            RuntimeException.class, () -> converted(root, outside, header, format)
        );
        String message = String.valueOf(refusal.getMessage());
        assertTrue(message.contains(REFUSAL), message);
        assertTrue(message.contains(outside.resolve("picture.png").toString()), message);
        assertFalse(Files.exists(root.resolve("document." + format.label())));
    }

    @Test
    @SneakyThrows
    void embedsAnImageInsideTheRepositoryAsBefore(@TempDir Path root, @TempDir Path outside) {
        Path page = converted(
            root, outside, ":data-uri:\n\n== Body\n\nimage::inside.png[A picture]", OutputFormat.HTML
        );
        assertTrue(Files.readString(page).contains("data:image/png;base64,"));
    }

    @Test
    @SneakyThrows
    void drawsABackCoverInsideTheRepositoryAsBefore(@TempDir Path root, @TempDir Path outside) {
        Path pdf = converted(root, outside, "\n== Body\n\n:back-cover-image: inside.png\n\nText.", OutputFormat.PDF);
        assertTrue(Files.size(pdf) > 0);
    }

    @SneakyThrows
    private static Path converted(Path root, Path outside, String header, OutputFormat format) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        ImageIO.write(picture(), "png", outside.resolve("picture.png").toFile());
        ImageIO.write(picture(), "png", root.resolve("inside.png").toFile());
        String lines = header.replace(LINE, "\n").replace(OUTSIDE, outside.toString());
        SafePath input = workspace.written("= Probe\n" + lines + "\n");
        new ConversionRun(ProjectRuleSet.of(root), input).produced(Set.of(format));
        return root.resolve("document." + format.label());
    }

    private static BufferedImage picture() {
        BufferedImage image = new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setColor(Color.RED);
        graphics.fillRect(0, 0, image.getWidth(), image.getHeight());
        graphics.dispose();
        return image;
    }
}
