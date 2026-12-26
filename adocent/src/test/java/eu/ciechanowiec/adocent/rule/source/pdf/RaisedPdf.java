package eu.ciechanowiec.adocent.rule.source.pdf;

import java.util.List;
import lombok.experimental.UtilityClass;

/**
 * A real PDF whose text layer positions small superscript glyphs beside ordinary unit numbers.
 */
@UtilityClass
public final class RaisedPdf {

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

    public static byte[] bytes() {
        List<String> objects = List.of(
            "<< /Type /Catalog /Pages 2 0 R >>",
            "<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
            "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Resources << /Font "
                + "<< /F1 5 0 R >> >> /Contents 4 0 R >>",
            "<< /Length " + CONTENT.length() + " >>\nstream\n" + CONTENT + "endstream",
            "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>"
        );
        return new PdfObjects(objects).bytes();
    }
}
