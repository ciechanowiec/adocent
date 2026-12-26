package eu.ciechanowiec.adocent.document.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.picture.PictureHeaders;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/*
 * How tall a block image is once printed: at the width the document states or its own, never wider
 * than the text nor taller than a page, and the height of a common figure wherever its file cannot or
 * may not be read.
 */
class PrintedPicturesTest {

    private static final double TEXT = 498.8;

    private static final double GAP = 12;

    private static final double CAPTION = 20;

    private static final double COMMON = TEXT * 0.6 + GAP;

    private static final double PRECISION = 0.01;

    private static final int[] WIDE = {1600, 900};

    private static final int[] SMALL = {200, 100};

    private static final int[] TALL = {600, 3000};

    private static final int[] SQUARE = {800, 800};

    private static final int[] DENSE = {5669, 5669};

    private static final String SMALL_PICTURE = "small.png";

    private static final String WIDE_PICTURE = "wide.png";

    @Test
    void drawsAPictureWiderThanTheTextAtTheTextWidth(@TempDir Path root) {
        new PictureHeaders(root).png(WIDE_PICTURE, WIDE, new int[0], 1);
        assertEquals(
            TEXT * 900 / 1600 + GAP, pictures(root).points("image::wide.png[A diagram,width=1600]"), PRECISION
        );
        assertEquals(TEXT * 900 / 1600 + GAP, pictures(root).points("image::wide.png[A diagram]"), PRECISION);
    }

    /*
     * A pixel is drawn at three quarters of a point, whatever density the file states, so a picture
     * narrower than the text keeps its own size.
     */
    @Test
    void drawsANarrowPictureAtThreeQuartersOfAPointToAPixel(@TempDir Path root) {
        new PictureHeaders(root).png(SMALL_PICTURE, SMALL, new int[0], 1);
        new PictureHeaders(root).png("dense.png", SMALL, DENSE, 1);
        assertEquals(75 + GAP, pictures(root).points("image::small.png[An icon]"), PRECISION);
        assertEquals(75 + GAP, pictures(root).points("image::dense.png[An icon]"), PRECISION);
    }

    @Test
    void drawsAPictureAtTheWidthItsAttributesState(@TempDir Path root) {
        new PictureHeaders(root).png("square.png", SQUARE, new int[0], 1);
        PrintedPictures pictures = pictures(root);
        assertEquals(TEXT / 2 + GAP, pictures.points("image::square.png[A chart,pdfwidth=50%]"), PRECISION);
        assertEquals(144 + GAP, pictures.points("image::square.png[A chart,pdfwidth=2in]"), PRECISION);
        assertEquals(120 + GAP, pictures.points("image::square.png[A chart,pdfwidth=120]"), PRECISION);
        assertEquals(TEXT / 4 + GAP, pictures.points("image::square.png[A chart,scaledwidth=25%]"), PRECISION);
        assertEquals(225 + GAP, pictures.points("image::square.png[A chart,300]"), PRECISION);
        assertEquals(TEXT / 2 + GAP, pictures.points("image::square.png[A chart,pdfwidth=50%,width=100]"), PRECISION);
    }

    /*
     * A width can be a share of the text, a share of the width of the page, or left out between two
     * commas, which leaves the picture at its own width.
     */
    @Test
    void drawsAPictureAtAShareOfTheTextOrOfThePage(@TempDir Path root) {
        new PictureHeaders(root).png("square.png", SQUARE, new int[0], 1);
        PrintedPictures pictures = pictures(root);
        assertEquals(TEXT / 2 + GAP, pictures.points("image::square.png[A chart,width=50%]"), PRECISION);
        assertEquals(595.28 / 2 + GAP, pictures.points("image::square.png[A chart,pdfwidth=50vw]"), PRECISION);
        assertEquals(TEXT + GAP, pictures.points("image::square.png[A chart,]"), PRECISION);
        assertEquals(TEXT + GAP, pictures.points("image::square.png[\"]"), PRECISION);
    }

    @Test
    void fitsAPictureTallerThanAPageOnOnePageBesideItsCaption(@TempDir Path root) {
        new PictureHeaders(root).png("tall.png", TALL, new int[0], 1);
        assertEquals(PageFlow.PAGE, pictures(root).points("image::tall.png[A screen]"), PRECISION);
        assertEquals(PageFlow.PAGE, pictures(root).points("image::tall.png[A screen,title=\"A screen\"]"), PRECISION);
    }

    @Test
    void addsTheCaptionOfATitledPicture(@TempDir Path root) {
        new PictureHeaders(root).png(SMALL_PICTURE, SMALL, new int[0], 1);
        double plain = pictures(root).points("image::small.png[An icon]");
        double titled = pictures(root).points("image::small.png[\"An icon, small\",title=\"An icon, small\"]");
        assertEquals(CAPTION, titled - plain, PRECISION);
    }

    @Test
    void readsThePictureFromTheDirectoryOfThePictures(@TempDir Path root) {
        Path images = root.resolve("images");
        directory(images);
        new PictureHeaders(images).png(SMALL_PICTURE, SMALL, new int[0], 1);
        PrintedPictures pictures = new PrintedPictures(new ProjectRepository(root), images);
        assertEquals(75 + GAP, pictures.points("image::small.png[An icon]"), PRECISION);
    }

    @Test
    @SneakyThrows
    void givesAPictureItCannotReadTheHeightOfACommonFigure(@TempDir Path root) {
        Files.writeString(file(root.resolve("broken.png")), "no picture at all");
        PrintedPictures pictures = pictures(root);
        assertEquals(COMMON, pictures.points("image::missing.png[Gone]"), PRECISION);
        assertEquals(COMMON, pictures.points("image::https://example.com/remote.png[Remote]"), PRECISION);
        assertEquals(COMMON, pictures.points("image::broken.png[Broken]"), PRECISION);
        assertEquals(COMMON, pictures.points("image::[]"), PRECISION);
        directory(root.resolve("folder.png"));
        assertEquals(COMMON, pictures.points("image::folder.png[A folder]"), PRECISION);
    }

    @Test
    void neverReadsAPictureOutsideTheRepository(@TempDir Path outside) {
        Path root = outside.resolve("repository");
        directory(root);
        new PictureHeaders(outside).png(SMALL_PICTURE, SMALL, new int[0], 1);
        assertEquals(COMMON, pictures(root).points("image::../small.png[An icon]"), PRECISION);
        assertEquals(
            COMMON, pictures(root).points("image::" + outside.resolve(SMALL_PICTURE) + "[An icon]"), PRECISION
        );
    }

    @Test
    @SneakyThrows
    void neverReadsAPictureThroughASymbolicLink(@TempDir Path root) {
        Path real = new PictureHeaders(root).png(SMALL_PICTURE, SMALL, new int[0], 1);
        Files.createSymbolicLink(root.resolve("linked.png"), real);
        assertEquals(COMMON, pictures(root).points("image::linked.png[An icon]"), PRECISION);
    }

    /*
     * A file that states its size past the head the estimate reads first is read whole.
     */
    @Test
    void readsTheWholeFileWhenItsHeadIsCutShortOfItsSize(@TempDir Path root) {
        new PictureHeaders(root).annotatedPng("annotated.png", SMALL, 300 * 1024, DENSE);
        assertEquals(75 + GAP, pictures(root).points("image::annotated.png[An icon]"), PRECISION);
    }

    /*
     * An alternative text can run to thousands of characters, quoted and holding commas, and reading
     * the width beside it must not depend on how long it is.
     */
    @Test
    void readsTheAttributesBesideAnAlternativeTextOfAnyLength(@TempDir Path root) {
        new PictureHeaders(root).png(WIDE_PICTURE, WIDE, new int[0], 1);
        String alternative = "\"" + "A long, \\\"quoted\\\" description of a diagram. ".repeat(4000) + "\"";
        double height = pictures(root).points("image::wide.png[" + alternative + ",title=\"A diagram\",width=400]");
        assertEquals(300.0 * 900 / 1600 + CAPTION + GAP, height, PRECISION);
    }

    @Test
    void measuresAnSvgPictureByTheSizeItsRootStates(@TempDir Path root) {
        new PictureHeaders(root).svg("drawing.svg", "width=\"400px\" height=\"200px\"");
        assertTrue(pictures(root).points("image::drawing.svg[A drawing]") < COMMON);
        assertEquals(150 + GAP, pictures(root).points("image::drawing.svg[A drawing]"), PRECISION);
    }

    private static PrintedPictures pictures(Path root) {
        return new PrintedPictures(new ProjectRepository(root), root);
    }

    @SneakyThrows
    private static void directory(Path path) {
        Files.createDirectories(path);
    }

    @SneakyThrows
    private static Path file(Path path) {
        Files.createDirectories(path.getParent());
        return path;
    }
}
