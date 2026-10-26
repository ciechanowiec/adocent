package eu.ciechanowiec.adocent.rule.source;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import lombok.experimental.UtilityClass;

/**
 * A real PDF whose text layer positions small superscript glyphs beside ordinary unit numbers.
 */
@UtilityClass
final class RaisedPdf {

    private static final String CONTENT = """
        BT /F1 12 Tf 72 720 Td 20 TL
        (Art. 21) Tj /F1 7 Tf 4 Ts (1) Tj /F1 12 Tf 0 Ts (.) Tj T*
        (Art. 21) Tj /F1 7 Tf 4 Ts (2) Tj /F1 12 Tf 0 Ts (. Raised provision.) Tj T*
        (Art. 212. Ordinary provision.) Tj T*
        (\\247 1) Tj /F1 7 Tf 4 Ts (1) Tj /F1 12 Tf 0 Ts (.) Tj T*
        (word) Tj /F1 7 Tf 4 Ts (9) Tj /F1 12 Tf 0 Ts ( next.) Tj T*
        (Art. 300) Tj /F1 7 Tf 4 Ts (16) Tj /F1 12 Tf 0 Ts (.) Tj T*
        (Art. 51) Tj /F1 7 Tf 0 Ts (2) Tj /F1 12 Tf 0 Ts (.) Tj T*
        (Art. 61) Tj /F1 7 Tf 4 Ts (a) Tj /F1 12 Tf 0 Ts (.) Tj
        ET
        """;

    static byte[] bytes() {
        List<String> objects = List.of(
            "<< /Type /Catalog /Pages 2 0 R >>",
            "<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
            "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Resources << /Font "
                + "<< /F1 5 0 R >> >> /Contents 4 0 R >>",
            "<< /Length " + CONTENT.length() + " >>\nstream\n" + CONTENT + "endstream",
            "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>"
        );
        StringBuilder built = new StringBuilder("%PDF-1.4\n");
        List<String> entries = new ArrayList<>(List.of("0000000000 65535 f \n"));
        for (int index = 0; index < objects.size(); index++) {
            entries.add("%010d 00000 n ".formatted(built.length()) + '\n');
            built.append(index + 1).append(" 0 obj\n").append(objects.get(index)).append("\nendobj\n");
        }
        String closing = "xref\n0 " + entries.size() + "\n" + String.join("", entries)
            + "trailer\n<< /Size " + entries.size() + " /Root 1 0 R >>\nstartxref\n" + built.length() + "\n%%EOF\n";
        return built.append(closing).toString().getBytes(StandardCharsets.US_ASCII);
    }
}
