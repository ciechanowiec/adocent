package eu.ciechanowiec.adocent.rule.source.recognition;

import eu.ciechanowiec.adocent.rule.source.pdf.PdfDocuments;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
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
 * <p>The pages are rendered inside the process by the library that reads the text layer. A scan
 * stored as JBIG2 is decoded by the image plugin the JAR carries beside it, and one stored
 * as JPEG 2000 by the decoder adocent carries itself, which runs as WebAssembly, so no page needs a
 * native library of the host. A page is rendered into memory and recognized straight away, so no
 * picture is ever written out.
 *
 * <p>The pages are read a few at a time side by side, because the models read one page at a time on
 * one thread, while a page is read as the same text whichever thread read it. A page rendered for the
 * models takes a large part of the heap, so a long scan read all at once on a machine with many
 * processors would exhaust it. A loaded document is not safe to render from two threads, so each page
 * is rendered from a document loaded for that page alone, which reads only the objects the page draws.
 *
 * @param file the archived document
 */
public record RasterizedPages(Path file) {

    private static final float DOTS_PER_INCH = 300;

    private static final int READ_TOGETHER = 4;

    private static final String LINE_BREAK = "\n";

    /**
     * Recognizes the text of the rendered pages.
     *
     * @return the recognized text, or nothing when the pages could not be rendered or none was
     *         recognized
     */
    public Optional<String> recognized() {
        int pages = this.pages();
        List<String> read = IntStream.iterate(0, first -> first < pages, first -> first + READ_TOGETHER)
            .mapToObj(first -> this.together(first, Math.min(first + READ_TOGETHER, pages)))
            .flatMap(List::stream)
            .toList();
        return read.isEmpty() ? Optional.empty() : Optional.of(String.join(LINE_BREAK, read));
    }

    private List<String> together(int first, int end) {
        return IntStream.range(first, end)
            .parallel()
            .mapToObj(this::pageText)
            .flatMap(Optional::stream)
            .toList();
    }

    /*
     * A file the library cannot open as a document has no page to render.
     */
    private int pages() {
        try (PDDocument document = PdfDocuments.opened(this.file())) {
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
        try (PDDocument document = PdfDocuments.opened(this.file())) {
            BufferedImage picture = new PDFRenderer(document).renderImageWithDPI(page, DOTS_PER_INCH, ImageType.RGB);
            return new Recognition(picture).said();
        } catch (IOException _) {
            return Optional.empty();
        }
    }
}
