package eu.ciechanowiec.adocent.fixture;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

/**
 * One page-described document carrying a text layer, written by hand.
 *
 * <p>The fixtures need a page-described document whose text an external extractor reads back, and
 * the smallest such document is five objects and a cross-reference table. Writing it here rather
 * than carrying it is what keeps the corpus free of a binary that no one can read or amend, and the
 * bytes are pure ASCII, so the offsets the table records are the character offsets they are counted
 * as.
 *
 * @param lines the wording the page carries, one line under the next
 */
record WrittenPdf(List<String> lines) {

    private static final String OPENING = "%PDF-1.4\n";

    private static final String FREE = "0000000000 65535 f \n";

    /*
     * The room the written document takes. It is given at the start rather than grown into,
     * because the offsets the cross-reference table records are counted as the bytes are appended.
     */
    private static final int ROOM = 4096;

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
        List<String> objects = this.objects();
        StringBuilder built = new StringBuilder(ROOM).append(OPENING);
        Collection<Integer> offsets = new ArrayList<>();
        int number = 1;
        for (String body : objects) {
            offsets.add(built.length());
            built.append(number).append(" 0 obj\n").append(body).append("\nendobj\n");
            number += 1;
        }
        int table = built.length();
        built.append("xref\n0 ").append(objects.size() + 1).append('\n').append(FREE);
        /*
         * The line break is appended rather than written into the format string, because "%n"
         * is whatever the platform ends a line with and an entry of this table is exactly
         * twenty bytes wide.
         */
        offsets.forEach(offset -> built.append("%010d 00000 n ".formatted(offset)).append('\n'));
        built.append("trailer\n<< /Size ")
            .append(objects.size() + 1)
            .append(" /Root 1 0 R >>\nstartxref\n")
            .append(table)
            .append("\n%%EOF\n");
        return built.toString().getBytes(StandardCharsets.US_ASCII);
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
