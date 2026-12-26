package eu.ciechanowiec.adocent.rule.source.recognition;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;
import lombok.SneakyThrows;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * What recognition reads in the rendered pages of a scanned document, and in a file that is no
 * document at all.
 *
 * <p>The scanned documents are the ones carried in the test resources, because no generator writes a
 * page that is a picture of print. A file the renderer cannot open renders no page, so nothing is
 * recognized.
 *
 * <p>Two scans of the PDF corpus store their pages the way a digitized book commonly does: a page
 * picture in JPEG or JPEG 2000 under a JBIG2 mask of its print. The first renders blank without both
 * decoders and the second without the JBIG2 one, so each holds one of the decoders in place.
 */
class RasterizedPagesTest {

    private static final Path STATUTE
        = Path.of("src", "test", "resources", "sources", "scanned-statute-1919.pdf");

    private static final Path CORPUS = Path.of("src", "test", "resources", "pdf-corpus");

    private static final String LINE = "wydawania Dziennika Ustaw Rzeczypospolitej Polskiej.";

    private static final String NEXT_PAGE_LINE
        = "inaczej nie postanowiono, po upływie dni 14-tu po dniu ich ogłoszenia.";

    private static final Path JPEG_2000_SCAN = CORPUS.resolve("derived-image-only-alice-1911.pdf");

    private static final String DOCUMENT = "not-a-document.pdf";

    private static final String PROSE = "not a document";

    @Test
    void recognizesTheWordingOfAScannedDocument() {
        assertTrue(new RasterizedPages(STATUTE).recognized().orElseThrow().rows().contains(LINE));
    }

    @Test
    void handsThePagesBackInTheirOrder() {
        String read = new RasterizedPages(STATUTE).recognized().orElseThrow().rows();
        assertTrue(read.indexOf(LINE) < read.indexOf(NEXT_PAGE_LINE), read);
    }

    @Test
    void readsEveryPageOfAScanLongerThanTheFewReadTogether(@TempDir Path workspace) {
        String read = new RasterizedPages(lengthened(workspace)).recognized().orElseThrow().rows();
        assertEquals(5, read.split(Pattern.quote(LINE), -1).length - 1, read);
        assertTrue(read.lastIndexOf(LINE) < read.indexOf(NEXT_PAGE_LINE), read);
    }

    @Test
    void decodesAPagePictureStoredAsJpeg2000UnderAJbig2Mask() {
        String read = new RasterizedPages(JPEG_2000_SCAN).recognized().orElseThrow().rows();
        assertTrue(read.contains("had never before seen a rabbit with either a waist-"), read);
    }

    @Test
    void decodesAJbig2MaskOverAJpegPagePicture() {
        String read = new RasterizedPages(CORPUS.resolve("derived-image-only-white-nights.pdf")).recognized()
            .orElseThrow().rows();
        assertTrue(read.contains("So now you understand, reader, in what sense I am acquainted"), read);
    }

    @Test
    @SneakyThrows
    void readsNothingOutOfAFileThatIsNoDocument(@TempDir Path workspace) {
        Path file = workspace.resolve(DOCUMENT);
        Files.writeString(file, PROSE);
        assertTrue(new RasterizedPages(file).recognized().isEmpty());
    }

    /*
     * The first page of the statute five times, and then the page that follows it.
     */
    @SneakyThrows
    private static Path lengthened(Path workspace) {
        Path file = workspace.resolve("lengthened.pdf");
        try (PDDocument statute = Loader.loadPDF(STATUTE.toFile()); PDDocument longer = new PDDocument()) {
            for (int page : new int[] {0, 0, 0, 0, 0, 1}) {
                longer.importPage(statute.getPage(page));
            }
            longer.save(file.toFile());
        }
        return file;
    }
}
