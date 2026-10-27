package eu.ciechanowiec.adocent.rule.source;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * An ASCII PDF object graph with exact byte offsets in its cross-reference table.
 *
 * @param objects the catalog first, followed by its referenced objects
 */
record PdfObjects(List<String> objects) {

    private static final String FREE = "0000000000 65535 f \n";

    private static final int ROOM = 4096;

    PdfObjects {
        objects = List.copyOf(objects);
    }

    byte[] bytes() {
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
