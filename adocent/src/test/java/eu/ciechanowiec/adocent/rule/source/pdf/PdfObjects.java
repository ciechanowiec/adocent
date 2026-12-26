package eu.ciechanowiec.adocent.rule.source.pdf;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * An ASCII PDF object graph with exact byte offsets in its cross-reference table.
 *
 * <p>The bytes are pure ASCII, so the offsets the table records are the character offsets they are
 * counted as, and each entry of the table is exactly twenty bytes wide.
 *
 * @param objects the catalog first, followed by its referenced objects
 */
public record PdfObjects(List<String> objects) {

    private static final String FREE = "0000000000 65535 f \n";

    /*
     * The room the written document takes. It is given at the start rather than grown into,
     * because the offsets the cross-reference table records are counted as the bytes are appended.
     */
    private static final int ROOM = 4096;

    /**
     * Copies the objects so that the graph stays the graph it was described as.
     */
    public PdfObjects {
        objects = List.copyOf(objects);
    }

    /**
     * Writes the objects in their order, numbered from one, followed by the cross-reference table and
     * the trailer naming the first object as the catalog.
     *
     * @return the bytes of the document
     */
    public byte[] bytes() {
        StringBuilder built = new StringBuilder(ROOM).append("%PDF-1.4\n");
        List<String> entries = new ArrayList<>(List.of(FREE));
        for (int index = 0; index < this.objects().size(); index++) {
            entries.add("%010d 00000 n ".formatted(built.length()) + '\n');
            built.append(index + 1).append(" 0 obj\n").append(this.objects().get(index)).append("\nendobj\n");
        }
        String closing = "xref\n0 " + entries.size() + "\n" + String.join("", entries) + "trailer\n<< /Size "
            + entries.size() + " /Root 1 0 R >>\nstartxref\n" + built.length() + "\n%%EOF\n";
        return built.append(closing).toString().getBytes(StandardCharsets.US_ASCII);
    }
}
