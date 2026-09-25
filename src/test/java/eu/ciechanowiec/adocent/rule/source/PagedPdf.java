package eu.ciechanowiec.adocent.rule.source;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * A page-described document of several pages carrying a text layer, written by hand.
 *
 * <p>The page locators are read from the pages the external extractor tells apart, so the document is
 * a real one that the extractor reads back. It is written as the one-page document of the fixture
 * corpus is, from pure ASCII, so that the offsets the cross-reference table records are the character
 * offsets they are counted as. A document may also carry page labels numbering its first two pages in lowercase Roman
 * numerals and the rest from 1, the way a report numbers its front matter apart. The extractor does not
 * read them, and the documents that carry them also print the number on the page, which is what the
 * labels are here to stand beside.
 *
 * @param pages    the wording of each page, one line under the next
 * @param labelled whether the document carries page labels
 */
public record PagedPdf(List<List<String>> pages, boolean labelled) {

    private static final String FREE = "0000000000 65535 f \n";

    private static final int FIRST_PAGE = 4;

    /*
     * The room the written document takes, given at the start rather than grown into.
     */
    private static final int ROOM = 4096;

    /**
     * Copies the pages so that the document stays the one it was described as.
     */
    public PagedPdf {
        pages = pages.stream().map(List::copyOf).toList();
    }

    @Override
    public List<List<String>> pages() {
        return List.copyOf(this.pages);
    }

    /**
     * Writes the document.
     *
     * @return the bytes of the document
     */
    public byte[] bytes() {
        List<String> objects = this.objects();
        StringBuilder built = new StringBuilder(ROOM).append("%PDF-1.4\n");
        List<String> entries = new ArrayList<>(List.of(FREE));
        for (int index = 0; index < objects.size(); index++) {
            entries.add("%010d 00000 n ".formatted(built.length()) + '\n');
            built.append(index + 1).append(" 0 obj\n").append(objects.get(index)).append("\nendobj\n");
        }
        String closing = "xref\n0 " + entries.size() + "\n" + String.join("", entries) + "trailer\n<< /Size "
            + entries.size() + " /Root 1 0 R >>\nstartxref\n" + built.length() + "\n%%EOF\n";
        return built.append(closing).toString().getBytes(StandardCharsets.US_ASCII);
    }

    /*
     * The catalog, the page tree and the font come first, then each page followed by what it paints.
     */
    private List<String> objects() {
        String kids = IntStream.range(0, this.pages().size())
            .mapToObj(index -> (FIRST_PAGE + 2 * index) + " 0 R")
            .collect(Collectors.joining(" "));
        String labels = this.labelled() ? " /PageLabels << /Nums [0 << /S /r >> 2 << /S /D >>] >>" : "";
        List<String> objects = new ArrayList<>(
            List.of(
                "<< /Type /Catalog /Pages 2 0 R" + labels + " >>",
                "<< /Type /Pages /Kids [" + kids + "] /Count " + this.pages().size() + " >>",
                "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>"
            )
        );
        for (int index = 0; index < this.pages().size(); index++) {
            objects.add(
                "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Resources << /Font << /F1 3 0 R >> >> "
                    + "/Contents " + (FIRST_PAGE + 2 * index + 1) + " 0 R >>"
            );
            objects.add(streamed(painted(this.pages().get(index))));
        }
        return objects;
    }

    private static String painted(List<String> lines) {
        return "BT /F1 12 Tf 72 720 Td 16 TL "
            + lines.stream().map("(%s) Tj T* "::formatted).collect(Collectors.joining()) + "ET\n";
    }

    private static String streamed(String content) {
        return "<< /Length " + content.length() + " >>\nstream\n" + content + "endstream";
    }
}
