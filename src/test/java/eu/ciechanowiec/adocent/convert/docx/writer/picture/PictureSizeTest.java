package eu.ciechanowiec.adocent.convert.docx.writer.picture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The size of a picture is read from its bytes, with the density its format states, if any.
 */
class PictureSizeTest {

    private static final int[] SIZE = {600, 200};

    private static final int[] NONE = {};

    private static final byte[] NO_EXIF = {};

    private static final int METRE = 1;

    private static final int[] INCH = {2};

    private static final int[] DENSE_METRES = {5669, 11_811};

    private static final int[] SCREEN_METRES = {3780, 3780};

    private static final int[] JFIF_DPI = {1, 96, 96};

    private static final int[] JFIF_INCHES = {1, 200, 100};

    private static final int[] JFIF_CENTIMETRES = {2, 59, 59};

    private static final int[] JFIF_RATIO = {0, 1, 1};

    private static final int[] JFIF_NOTHING = {1, 0, 0};

    private static final int[] WHOLE = {150, 1};

    private static final int[] WIDER_WHOLE = {300, 1};

    private static final int[] FRACTION = {300, 2};

    private static final int[] NO_DOT = {0, 1};

    private static final int[] CENTIMETRES = {3};

    private static final Density JFIF_DENSITY = new Density(96, 96);

    private static final PictureSize DENSE_PNG = new PictureSize(600, 200, new Density(143, 299));

    private static final PictureSize GIF = new PictureSize(321, 161, Density.UNSTATED);

    private static final PictureSize INCH_JPEG = new PictureSize(600, 200, new Density(200, 100));

    private static final Density CENTIMETRE_JPEG = new Density(149, 149);

    private static final Density EXIF_BIG = new Density(150, 150);

    private static final Density EXIF_LITTLE = new Density(300, 300);

    private static final PictureSize SVG_UNITS = new PictureSize(266, 188, Density.SCREEN);

    private static final PictureSize SVG_PIXELS = new PictureSize(320, 165, Density.SCREEN);

    private static final PictureSize SVG_INCHES = new PictureSize(192, 188, Density.SCREEN);

    private static final PictureSize SVG_PICAS = new PictureSize(192, 96, Density.SCREEN);

    private static final PictureSize BOX_HEIGHT = new PictureSize(300, 200, Density.SCREEN);

    private static final PictureSize BOX_WHOLE = new PictureSize(400, 200, Density.SCREEN);

    private static final PictureSize BOX_WIDTH = new PictureSize(400, 100, Density.SCREEN);

    private static final PictureSize DRAWN = new PictureSize(600, 200, new Density(144, 72));

    private static final double DRAWN_WIDTH = 300;

    private static final double DRAWN_HEIGHT = 200;

    private static final int GIF_WIDTH = 321;

    private static final int GIF_HEIGHT = 161;

    private static final byte[] SCAN = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xDA};

    private static final String BOX = " viewBox=\" -0 0  400 200 \"";

    private static final String REFUSED = "is no PNG, JPEG, GIF or SVG picture: ";

    @Test
    void readsAPngAtTheWholeDotsToTheInchItsPhysicalDimensionsComeTo(@TempDir Path root) {
        assertEquals(DENSE_PNG, size(new PictureHeaders(root).png("a.png", SIZE, DENSE_METRES, METRE)));
    }

    @Test
    void readsAPngWhosePhysicalDimensionsStateNoUnitOrNoDotAtTheDensityOfNone(@TempDir Path root) {
        PictureHeaders files = new PictureHeaders(root);
        assertEquals(Density.UNSTATED, size(files.png("ratio.png", SIZE, SCREEN_METRES, 0)).density());
        assertEquals(Density.UNSTATED, size(files.png("tiny.png", SIZE, new int[] {1, 1}, METRE)).density());
        assertEquals(Density.UNSTATED, size(files.png("none.png", SIZE, NONE, METRE)).density());
    }

    @Test
    void readsAGifAtTheDensityOfNone(@TempDir Path root) {
        assertEquals(GIF, size(new PictureHeaders(root).gif("a.gif", GIF_WIDTH, GIF_HEIGHT)));
    }

    @Test
    void readsAJpegAtTheDensityItsJfifHeaderStatesInInchesOrCentimetres(@TempDir Path root) {
        PictureHeaders files = new PictureHeaders(root);
        assertEquals(INCH_JPEG, size(files.jpeg("in.jpg", SIZE, JFIF_INCHES, NO_EXIF)));
        assertEquals(CENTIMETRE_JPEG, size(files.jpeg("cm.jpg", SIZE, JFIF_CENTIMETRES, NO_EXIF)).density());
    }

    @Test
    void readsAJpegWhoseJfifHeaderStatesARatioOrNoDotAtTheDensityOfNone(@TempDir Path root) {
        PictureHeaders files = new PictureHeaders(root);
        assertEquals(Density.UNSTATED, size(files.jpeg("ratio.jpg", SIZE, JFIF_RATIO, NO_EXIF)).density());
        assertEquals(Density.UNSTATED, size(files.jpeg("zero.jpg", SIZE, JFIF_NOTHING, NO_EXIF)).density());
    }

    @Test
    void readsAJpegAtTheWholeDotsToTheInchItsExifDataStatesBeforeItsJfifHeader(@TempDir Path root) {
        PictureHeaders files = new PictureHeaders(root);
        byte[] big = PictureHeaders.exif(ByteOrder.BIG_ENDIAN, WHOLE, INCH);
        byte[] little = PictureHeaders.exif(ByteOrder.LITTLE_ENDIAN, WIDER_WHOLE, INCH);
        assertEquals(EXIF_BIG, size(files.jpeg("big.jpg", SIZE, JFIF_DPI, big)).density());
        assertEquals(EXIF_LITTLE, size(files.jpeg("little.jpg", SIZE, JFIF_RATIO, little)).density());
    }

    @Test
    void readsNoDensityFromApplicationSegmentsCarryingNeitherJfifNorExif(@TempDir Path root) {
        PictureHeaders files = new PictureHeaders(root);
        assertEquals(new PictureSize(SIZE[0], SIZE[1], Density.UNSTATED), size(files.foreignJpeg("foreign.jpg", SIZE)));
        assertEquals(new PictureSize(1, 1, Density.UNSTATED), size(files.foreignJpeg("dot.jpg", 1, 1)));
    }

    @Test
    void readsNoDensityFromExifDataInAnotherUnitOrNotStatedInWholeDots(@TempDir Path root) {
        PictureHeaders files = new PictureHeaders(root);
        byte[] centimetres = PictureHeaders.exif(ByteOrder.BIG_ENDIAN, WHOLE, CENTIMETRES);
        byte[] unitless = PictureHeaders.exif(ByteOrder.BIG_ENDIAN, WHOLE, NONE);
        byte[] fraction = PictureHeaders.exif(ByteOrder.BIG_ENDIAN, FRACTION, INCH);
        assertEquals(JFIF_DENSITY, size(files.jpeg("cm.jpg", SIZE, JFIF_DPI, centimetres)).density());
        assertEquals(JFIF_DENSITY, size(files.jpeg("unitless.jpg", SIZE, JFIF_DPI, unitless)).density());
        assertEquals(JFIF_DENSITY, size(files.jpeg("fraction.jpg", SIZE, JFIF_DPI, fraction)).density());
        byte[] nothing = PictureHeaders.exif(ByteOrder.BIG_ENDIAN, NO_DOT, INCH);
        assertEquals(JFIF_DENSITY, size(files.jpeg("nothing.jpg", SIZE, JFIF_DPI, nothing)).density());
    }

    @Test
    void readsAnSvgAtTheWholePixelsOfAScreenItsLengthsComeTo(@TempDir Path root) {
        PictureHeaders files = new PictureHeaders(root);
        assertEquals(SVG_UNITS, size(files.svg("units.svg", "width=\"200pt\" height=\"5cm\"")));
        assertEquals(SVG_PIXELS, size(files.svg("px.svg", "width=\"320.5px\" height=\"10em\"")));
        assertEquals(SVG_INCHES, size(files.svg("in.svg", "width=\"2inch\" height=\"50mm\"")));
        assertEquals(SVG_PICAS, size(files.svg("pc.svg", "width=\"12pc\" height=\"1in\"")));
    }

    @Test
    void takesTheLengthsAnSvgDoesNotStateInAFormItReadsFromItsViewBox(@TempDir Path root) {
        PictureHeaders files = new PictureHeaders(root);
        assertEquals(BOX_HEIGHT, size(files.svg("w.svg", "width=\"300\"" + BOX)));
        assertEquals(BOX_WHOLE, size(files.svg("p.svg", "width=\"100%\"" + BOX)));
        assertEquals(BOX_WIDTH, size(files.svg("h.svg", "width=\"2IN\" height=\"100\"" + BOX)));
    }

    @Test
    void givesAnSvgWhoseSizeNothingTellsTheSizeOfAPictureNothingTells(@TempDir Path root) {
        PictureHeaders files = new PictureHeaders(root);
        assertEquals(PictureSize.UNTOLD, size(files.svg("none.svg", "")));
        assertEquals(PictureSize.UNTOLD, size(files.svg("half.svg", "width=\"300\"")));
        assertEquals(PictureSize.UNTOLD, size(files.svg("fraction.svg", "viewBox=\"0 0 400.5 200\"")));
        assertEquals(PictureSize.UNTOLD, size(files.svg("three.svg", "viewBox=\"0 0 400\"")));
    }

    @Test
    void measuresThePointsAPictureIsDrawnAtByItsDensity() {
        assertEquals(DRAWN_WIDTH, DRAWN.horizontalPoints());
        assertEquals(DRAWN_HEIGHT, DRAWN.verticalPoints());
        assertEquals(3, DRAWN.ratio());
    }

    @Test
    @SneakyThrows
    void refusesAPictureCutShort(@TempDir Path root) {
        byte[] whole = Files.readAllBytes(new PictureHeaders(root).png("a.png", SIZE, NONE, METRE));
        FailedRunException refusal = assertThrows(
            FailedRunException.class, () -> PictureSize.of(Arrays.copyOf(whole, Long.BYTES), "cut.png")
        );
        assertEquals("The picture cut.png is cut short", refusal.getMessage());
    }

    @Test
    void refusesBytesThatHoldNoPicture() {
        FailedRunException text = assertThrows(
            FailedRunException.class, () -> PictureSize.of("plain text".getBytes(StandardCharsets.UTF_8), "a.png")
        );
        FailedRunException html = assertThrows(
            FailedRunException.class, () -> PictureSize.of("<html/>".getBytes(StandardCharsets.UTF_8), "b.svg")
        );
        FailedRunException empty = assertThrows(FailedRunException.class, () -> PictureSize.of(NO_EXIF, "c.svg"));
        assertTrue(String.valueOf(text.getMessage()).startsWith("The picture a.png " + REFUSED), text.getMessage());
        assertEquals("The picture b.svg " + REFUSED + "its root is no <svg>", html.getMessage());
        assertTrue(String.valueOf(empty.getMessage()).startsWith("The picture c.svg " + REFUSED), empty.getMessage());
    }

    @Test
    void refusesAJpegThatStatesNoFrameBeforeItsScan() {
        FailedRunException refusal = assertThrows(FailedRunException.class, () -> PictureSize.of(SCAN, "a.jpg"));
        assertEquals("The picture a.jpg " + REFUSED + "no JPEG frame states its size", refusal.getMessage());
    }

    @SneakyThrows
    private static PictureSize size(Path picture) {
        return PictureSize.of(Files.readAllBytes(picture), picture.getFileName().toString());
    }
}
