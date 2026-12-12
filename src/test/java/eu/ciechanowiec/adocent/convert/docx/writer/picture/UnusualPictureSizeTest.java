package eu.ciechanowiec.adocent.convert.docx.writer.picture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * A picture whose bytes end too soon, state no pixel or state a size too large to count stops the
 * conversion, and Exif data that points nowhere and an SVG size of no pixel are read as stating
 * nothing.
 */
class UnusualPictureSizeTest {

    private static final int[] SIZE = {600, 200};

    private static final int[] NONE = {};

    private static final byte[] NO_EXIF = {};

    private static final int METRE = 1;

    private static final int[] INCH = {2};

    private static final int[] JFIF_DPI = {1, 96, 96};

    private static final int[] WHOLE = {150, 1};

    private static final int[] OVERFLOWING = {-1, 1};

    private static final int GIF_WIDTH = 321;

    private static final int PNG_HEADED = 33;

    private static final int PNG_FIRST_CHUNK = 8;

    private static final int EXIF_DIRECTORY = 10;

    private static final int EXIF_PAST = 0x10000;

    private static final Density JFIF_DENSITY = new Density(96, 96);

    private static final PictureSize BOX_WHOLE = new PictureSize(400, 200, Density.SCREEN);

    private static final String BOX = " viewBox=\" -0 0  400 200 \"";

    private static final String REFUSED = "is no PNG, JPEG, GIF or SVG picture: ";

    @Test
    @SneakyThrows
    void refusesAPngWhoseBytesEndBeforeItsImageData(@TempDir Path root) {
        byte[] whole = Files.readAllBytes(new PictureHeaders(root).png("a.png", SIZE, NONE, METRE));
        FailedRunException refusal = assertThrows(
            FailedRunException.class, () -> PictureSize.of(Arrays.copyOf(whole, PNG_HEADED), "headed.png")
        );
        assertEquals("The picture headed.png is cut short", refusal.getMessage());
    }

    @Test
    @SneakyThrows
    void refusesAPngWhoseChunkRunsPastItsEnd(@TempDir Path root) {
        byte[] overlong = Files.readAllBytes(new PictureHeaders(root).png("a.png", SIZE, NONE, METRE));
        ByteBuffer.wrap(overlong).putInt(PNG_FIRST_CHUNK, overlong.length);
        FailedRunException refusal = assertThrows(
            FailedRunException.class, () -> PictureSize.of(overlong, "long.png")
        );
        assertEquals("The picture long.png is cut short", refusal.getMessage());
    }

    @Test
    void refusesAPngWiderThanTheWriterCounts(@TempDir Path root) {
        FailedRunException refusal = assertThrows(
            FailedRunException.class, () -> size(new PictureHeaders(root).png("wide.png", OVERFLOWING, NONE, METRE))
        );
        assertEquals(
            "The picture wide.png states the size 4294967295, which is too large to count", refusal.getMessage()
        );
    }

    @Test
    void refusesARasterPictureOfNoPixels(@TempDir Path root) {
        PictureHeaders files = new PictureHeaders(root);
        Path png = files.png("a.png", new int[] {0, SIZE[1]}, NONE, METRE);
        Path gif = files.gif("b.gif", GIF_WIDTH, 0);
        Path jpeg = files.jpeg("c.jpg", new int[] {0, 0}, JFIF_DPI, NO_EXIF);
        assertEquals(
            "The picture a.png is 0 by 200 pixels, which shows nothing",
            assertThrows(FailedRunException.class, () -> size(png)).getMessage()
        );
        assertEquals(
            "The picture b.gif is 321 by 0 pixels, which shows nothing",
            assertThrows(FailedRunException.class, () -> size(gif)).getMessage()
        );
        assertEquals(
            "The picture c.jpg is 0 by 0 pixels, which shows nothing",
            assertThrows(FailedRunException.class, () -> size(jpeg)).getMessage()
        );
    }

    @Test
    @SneakyThrows
    void refusesAJpegHoldingAByteThatIsNoMarkerBeforeItsScan(@TempDir Path root) {
        byte[] whole = Files.readAllBytes(new PictureHeaders(root).jpeg("a.jpg", SIZE, JFIF_DPI, NO_EXIF));
        byte[] corrupt = new byte[whole.length + 1];
        System.arraycopy(whole, 0, corrupt, 0, 2);
        System.arraycopy(whole, 2, corrupt, 3, whole.length - 2);
        FailedRunException refusal = assertThrows(FailedRunException.class, () -> PictureSize.of(corrupt, "a.jpg"));
        assertEquals(
            "The picture a.jpg " + REFUSED + "a byte that is no JPEG marker stands where a segment should start",
            refusal.getMessage()
        );
    }

    @Test
    void readsAJpegWhoseExifDataPointsNowhereAtTheDensityItsJfifHeaderStates(@TempDir Path root) {
        PictureHeaders files = new PictureHeaders(root);
        byte[] past = PictureHeaders.exif(ByteOrder.BIG_ENDIAN, WHOLE, INCH);
        ByteBuffer.wrap(past).putInt(EXIF_DIRECTORY, EXIF_PAST);
        byte[] beyond = PictureHeaders.exif(ByteOrder.BIG_ENDIAN, WHOLE, INCH);
        ByteBuffer.wrap(beyond).putInt(EXIF_DIRECTORY, -1);
        assertEquals(
            new PictureSize(SIZE[0], SIZE[1], JFIF_DENSITY), size(files.jpeg("past.jpg", SIZE, JFIF_DPI, past))
        );
        assertEquals(JFIF_DENSITY, size(files.jpeg("beyond.jpg", SIZE, JFIF_DPI, beyond)).density());
    }

    @Test
    void givesAnSvgWhoseWidthOrHeightComesToNoPixelTheSizeOfAPictureNothingTells(@TempDir Path root) {
        PictureHeaders files = new PictureHeaders(root);
        assertEquals(PictureSize.UNTOLD, size(files.svg("negative.svg", "viewBox=\"0 0 -100 50\"")));
        assertEquals(PictureSize.UNTOLD, size(files.svg("zero.svg", "width=\"0\" height=\"0.5\"")));
        assertEquals(BOX_WHOLE, size(files.svg("boxed.svg", "width=\"0\" height=\"-1\"" + BOX)));
    }

    @Test
    void readsAnSvgAsLargeAsTheWriterCounts(@TempDir Path root) {
        assertEquals(
            new PictureSize(Integer.MAX_VALUE, 1, Density.SCREEN),
            size(new PictureHeaders(root).svg("edge.svg", "viewBox=\"-9 0 2147483647 1\""))
        );
    }

    @Test
    void refusesAnSvgLargerThanTheWriterCounts(@TempDir Path root) {
        PictureHeaders files = new PictureHeaders(root);
        Path box = files.svg("box.svg", "viewBox=\"0 0 10 2147483648\"");
        Path wide = files.svg("wide.svg", "width=\"30000000000in\" height=\"1\"");
        assertEquals(
            "The picture box.svg states the size 2147483648, which is too large to count",
            assertThrows(FailedRunException.class, () -> size(box)).getMessage()
        );
        assertEquals(
            "The picture wide.svg states the size 30000000000in, which is too large to count",
            assertThrows(FailedRunException.class, () -> size(wide)).getMessage()
        );
    }

    @SneakyThrows
    private static PictureSize size(Path picture) {
        return PictureSize.of(Files.readAllBytes(picture), picture.getFileName().toString());
    }
}
