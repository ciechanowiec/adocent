package eu.ciechanowiec.adocent.fixture;

import eu.ciechanowiec.adocent.rule.source.pdf.PdfObjects;
import java.util.List;
import java.util.stream.Collectors;

/**
 * One page-described document carrying a text layer, written by hand.
 *
 * <p>The fixtures need a page-described document whose text an external extractor reads back, and
 * the smallest such document is five objects and a cross-reference table. Writing it here rather
 * than carrying it is what keeps the corpus free of a binary that no one can read or amend.
 *
 * @param lines the wording the page carries, one line under the next
 */
record WrittenPdf(List<String> lines) {

    /**
     * Copies the wording so that the page stays the page it was described as.
     */
    WrittenPdf {
        lines = List.copyOf(lines);
    }

    @Override
    public List<String> lines() {
        return List.copyOf(this.lines);
    }

    /**
     * Writes a page-described document carrying the wording of the generated sources.
     *
     * @return the bytes of the document
     */
    static byte[] bytes() {
        return new WrittenPdf(ArchivedText.LINES).written();
    }

    /**
     * Writes a page-described document whose one page carries no wording at all.
     *
     * <p>Such a document has a text layer that says nothing and a page that renders white, so no
     * text is read out of it and none is recognized in it, which is what the fixtures about an
     * unverifiable quote need.
     *
     * @return the bytes of the document
     */
    static byte[] blank() {
        return new WrittenPdf(List.of()).written();
    }

    private byte[] written() {
        return new PdfObjects(this.objects()).bytes();
    }

    private List<String> objects() {
        return List.of(
            "<< /Type /Catalog /Pages 2 0 R >>",
            "<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
            "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Resources << /Font "
                + "<< /F1 5 0 R >> >> /Contents 4 0 R >>",
            streamed(this.painted()),
            "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>"
        );
    }

    private String painted() {
        return "BT /F1 12 Tf 72 720 Td 16 TL %sET%n".formatted(
            this.lines().stream().map("(%s) Tj T* "::formatted).collect(Collectors.joining())
        );
    }

    private static String streamed(String content) {
        return "<< /Length %d >>%nstream%n%sendstream".formatted(content.length(), content);
    }
}
