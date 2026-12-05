package eu.ciechanowiec.adocent.rule.source;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;

/**
 * The pages of one archived page-described document, rendered as pictures and recognized.
 *
 * <p>A document that carries no text layer holds its wording in pictures of its pages, and a
 * picture is recognized rather than read. Every page is therefore rendered as a picture at three
 * hundred dots per inch, which is the resolution a scanned page is kept at, and the pictures are
 * handed back one under the other in the order of the pages, so that a wording running over a page
 * break is still one wording.
 *
 * <p>The pages are rendered inside the process by the library that reads the text layer, and a scan
 * stored as JBIG2 or JPEG 2000 is decoded by the image plugins the runtime image carries beside it,
 * the second through the OpenJPEG library of the system. A document holding a picture this process
 * cannot decode stops the run rather than being read as pages without wording. A page is rendered
 * into memory and recognized straight away, so no picture is ever written out.
 *
 * <p>The pages are read side by side, because the models read one page at a time on one thread and
 * a scanned document has as many pages as it has, while a page is read as the same text whichever
 * thread read it. A loaded document is not safe to render from two threads, so each page is rendered
 * from a document loaded for that page alone, which reads only the objects the page draws.
 *
 * @param file     the archived document
 * @param decoding whether this process can decode a picture stored as JPEG 2000
 */
record RasterizedPages(Path file, Jpeg2000Decoding decoding) {

    private static final float DOTS_PER_INCH = 300;

    private static final String LINE_BREAK = "\n";

    /**
     * Names the pages of a document, to be decoded with what this process can decode.
     *
     * @param file the archived document
     */
    RasterizedPages(Path file) {
        this(file, Jpeg2000Decoding.installed());
    }

    /**
     * Recognizes the text of the rendered pages.
     *
     * @return the recognized text, or nothing when the pages could not be rendered or none was
     *         recognized
     * @throws eu.ciechanowiec.adocent.host.FailedRunException when the document holds a picture stored
     *                                                         as JPEG 2000 this process cannot decode
     */
    Optional<String> recognized() {
        List<String> read = IntStream.range(0, this.pages())
            .parallel()
            .mapToObj(this::pageText)
            .flatMap(Optional::stream)
            .toList();
        return read.isEmpty() ? Optional.empty() : Optional.of(String.join(LINE_BREAK, read));
    }

    /*
     * A file the library cannot open as a document has no page to render.
     */
    private int pages() {
        try (PDDocument document = Loader.loadPDF(this.file().toFile())) {
            this.decoding().check(document, this.file());
            return document.getNumberOfPages();
        } catch (IOException _) {
            return 0;
        }
    }

    /*
     * A page the library fails to render is a page no text was read in, like a picture the runtime
     * fails to decode, and the pages that were read still stand.
     */
    private Optional<String> pageText(int page) {
        try (PDDocument document = Loader.loadPDF(this.file().toFile())) {
            BufferedImage picture = new PDFRenderer(document).renderImageWithDPI(page, DOTS_PER_INCH, ImageType.RGB);
            return new Recognition(picture).said();
        } catch (IOException _) {
            return Optional.empty();
        }
    }
}
