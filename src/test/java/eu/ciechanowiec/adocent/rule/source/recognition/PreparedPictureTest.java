package eu.ciechanowiec.adocent.rule.source.recognition;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * What recognition reads in a picture of each size the normalization treats differently, in a
 * picture of the one format the runtime decodes only through its plugin, and in a file that is no
 * picture at all.
 *
 * <p>A picture narrower than the longer side is enlarged to it, one wider is reduced to it, and a
 * small one is enlarged past the factor the old preparation stopped at. A file the runtime cannot
 * decode is read as no picture, so nothing is read in it.
 */
class PreparedPictureTest {

    private static final String SENTENCE = "The retention period is 90 calendar days.";

    private static final Path WEBP = Path.of("src", "test", "resources", "sources", "sample.webp");

    private static final String PICTURE = "picture.png";

    private static final String FORMAT = "png";

    private static final String PROSE = "not a picture";

    private static final String OPENING = "PNG\r\n";

    private static final String CLOSING = "\ncut short";

    private static final int HIGH_BIT = 0x89;

    private static final int SUBSTITUTE = 0x1A;

    private static final int NARROW = 500;

    private static final int USUAL = 1000;

    private static final int WIDE = 2200;

    private static final int HEIGHT = 140;

    private static final int SMALL = 20;

    private static final int LARGE = 44;

    private static final int LEFT = 30;

    private static final int BASELINE = 95;

    @Test
    void recognizesTheSentenceInAPictureItEnlarges(@TempDir Path workspace) {
        Path picture = drawn(workspace, USUAL, LARGE);
        assertTrue(new PreparedPicture(picture).recognized().orElseThrow().rows().contains(SENTENCE));
    }

    @Test
    void recognizesTheSentenceInAPictureItReduces(@TempDir Path workspace) {
        Path picture = drawn(workspace, WIDE, LARGE);
        assertTrue(new PreparedPicture(picture).recognized().orElseThrow().rows().contains(SENTENCE));
    }

    @Test
    void recognizesTheSentenceInASmallPictureItEnlargesPastThreefold(@TempDir Path workspace) {
        Path picture = drawn(workspace, NARROW, SMALL);
        assertTrue(new PreparedPicture(picture).recognized().orElseThrow().rows().contains(SENTENCE));
    }

    @Test
    void recognizesTheSentenceInAWebpPictureThePluginDecodes() {
        assertTrue(new PreparedPicture(WEBP).recognized().orElseThrow().rows().contains(SENTENCE));
    }

    @Test
    @SneakyThrows
    void readsNothingOutOfAFileThatIsNoPicture(@TempDir Path workspace) {
        Path file = workspace.resolve(PICTURE);
        Files.writeString(file, PROSE);
        assertTrue(new PreparedPicture(file).recognized().isEmpty());
    }

    @Test
    @SneakyThrows
    void readsNothingOutOfAPictureCutShort(@TempDir Path workspace) {
        Path file = workspace.resolve(PICTURE);
        Files.write(file, cutShort());
        assertTrue(new PreparedPicture(file).recognized().isEmpty());
    }

    /*
     * The eight bytes every picture of the format opens with, followed by nothing a decoder can
     * read, so that the decoder fails over the bytes rather than answering that they are no picture.
     */
    @SneakyThrows
    private static byte[] cutShort() {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        bytes.write(HIGH_BIT);
        bytes.write(OPENING.getBytes(StandardCharsets.US_ASCII));
        bytes.write(SUBSTITUTE);
        bytes.write(CLOSING.getBytes(StandardCharsets.US_ASCII));
        return bytes.toByteArray();
    }

    @SneakyThrows
    private static Path drawn(Path workspace, int width, int size) {
        BufferedImage canvas = new BufferedImage(width, HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D brush = canvas.createGraphics();
        brush.setColor(Color.WHITE);
        brush.fillRect(0, 0, width, HEIGHT);
        brush.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        brush.setColor(Color.BLACK);
        brush.setFont(new Font(Font.SERIF, Font.PLAIN, size));
        brush.drawString(SENTENCE, LEFT, BASELINE);
        brush.dispose();
        Path picture = workspace.resolve(PICTURE);
        ImageIO.write(canvas, FORMAT, picture.toFile());
        return picture;
    }
}
