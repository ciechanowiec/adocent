package eu.ciechanowiec.adocent.rule.diagram.drawio;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import lombok.SneakyThrows;
import lombok.experimental.UtilityClass;

/**
 * Small original XML models and their actual compressed encodings for boundary tests.
 */
@UtilityClass
final class DrawioExamples {

    static String model(String cells) {
        return "<mxGraphModel><root><mxCell id=\"0\"/><mxCell id=\"1\" parent=\"0\"/>"
            + cells + "</root></mxGraphModel>";
    }

    static String vertex(String language, String geometry) {
        return "<mxCell id=\"a\" vertex=\"1\" parent=\"1\" value=\""
            + ("en".equals(language) ? "Start" : "Początek") + "\"><mxGeometry as=\"geometry\" "
            + geometry + "/></mxCell>";
    }

    static DrawioAssessment assessed(String cells) {
        return new DrawioModels(new DrawioBudget()).assessed(model(cells));
    }

    static String page(String payload) {
        return "<mxfile><diagram id=\"page-one\">" + payload + "</diagram></mxfile>";
    }

    @SneakyThrows
    static byte[] compressed(byte[] content) {
        try (
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            Deflater deflater = new Deflater(Deflater.DEFAULT_COMPRESSION, true);
            DeflaterOutputStream stream = new DeflaterOutputStream(output, deflater)
        ) {
            stream.write(content);
            stream.finish();
            return output.toByteArray();
        }
    }

    static String encoded(String content) {
        return Base64.getEncoder().encodeToString(compressed(content.getBytes(StandardCharsets.UTF_8)));
    }
}
