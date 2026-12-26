package eu.ciechanowiec.adocent.rule.diagram.drawio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.zip.CRC32;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Corrupt and unsupported image transports cannot masquerade as graph geometry defects.
 */
class DrawioContainersTest {

    private static final String PNG_FORMAT = "png";

    private static final String SVG_FORMAT = "svg";

    private static final Path PNG = Path.of("src/test/resources/drawio/transport/valid-transport-only.drawio.png");

    private static final int SIGNATURE = 8;

    private static final int HEADER = 25;

    private static final int FRAMING = 12;

    @Test
    @SneakyThrows
    void leavesAnOrdinaryPngWithoutSourceUnassessed() {
        byte[] png = Files.readAllBytes(PNG);
        byte[] ordinary = withModel(png, new byte[0]);
        DrawioAssessment result = new DrawioAsset(PNG_FORMAT, new DrawioBudget()).assessed(ordinary);
        assertFalse(result.supported());
        assertEquals(List.of(), result.issues());
    }

    @ParameterizedTest
    @ValueSource(strings = {"tEXt", "iTXt"})
    @SneakyThrows
    void doesNotGuessUnsupportedPngTextEncodings(String kind) {
        byte[] png = Files.readAllBytes(PNG);
        byte[] text = "mxGraphModel\0arbitrary".getBytes(StandardCharsets.ISO_8859_1);
        DrawioAssessment result = new DrawioAsset(PNG_FORMAT, new DrawioBudget()).assessed(
            withModel(png, chunk(kind, text))
        );
        assertFalse(result.supported());
        assertEquals(List.of(), result.issues());
    }

    @Test
    @SneakyThrows
    void leavesDuplicateUnsupportedMetadataUnassessed() {
        byte[] model = chunk("tEXt", "mxGraphModel\0arbitrary".getBytes(StandardCharsets.ISO_8859_1));
        DrawioAssessment result = new DrawioAsset(PNG_FORMAT, new DrawioBudget()).assessed(
            withModel(Files.readAllBytes(PNG), joined(model, model))
        );
        assertFalse(result.supported());
        assertEquals(List.of(), result.issues());
    }

    @ParameterizedTest
    @ValueSource(strings = {"duplicate", "method", "length", "truncated", "checksum"})
    @SneakyThrows
    void diagnosesIdentifiedPngSourceCorruptionBeforeDecoding(String mutation) {
        byte[] png = Files.readAllBytes(PNG);
        int start = SIGNATURE + HEADER;
        int length = ByteBuffer.wrap(png, start, Integer.BYTES).getInt() + FRAMING;
        byte[] model = Arrays.copyOfRange(png, start, start + length);
        byte[] changed = switch (mutation) {
            case "duplicate" -> withModel(png, joined(model, model));
            case "method" -> withModel(png, chunk("zTXt", "mxGraphModel\0\1abc".getBytes(StandardCharsets.ISO_8859_1)));
            case "length" -> joined(png, ByteBuffer.allocate(FRAMING).putInt(Integer.MAX_VALUE).array());
            case "truncated" -> Arrays.copyOf(png, png.length - 1);
            case "checksum" -> joined(png, new byte[] {1});
            case null, default -> throw new IllegalArgumentException(mutation);
        };
        DrawioAssessment result = new DrawioAsset(PNG_FORMAT, new DrawioBudget()).assessed(changed);
        assertEquals(List.of("DrawioParse"), result.issues().stream().map(DrawioIssue::rule).toList());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "not a PNG"})
    void refusesAnUnreadableImageWithoutInventingDrawioSource(String text) {
        assertThrows(
            FailedRunException.class, () -> new DrawioAsset(PNG_FORMAT, new DrawioBudget())
                .assessed(text.getBytes(StandardCharsets.UTF_8))
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"<svg content=\"&lt;unrelated\"/>", "<svg/>", "<svg content=\"YWJj\"/>", "<other/>",
            "<svg content=\"opaque\"/>"}
    )
    void leavesAbsentAndUnsupportedSvgSourceUnassessed(String svg) {
        DrawioAssessment result = new DrawioAsset(SVG_FORMAT, new DrawioBudget()).assessed(
            svg.getBytes(StandardCharsets.UTF_8)
        );
        assertFalse(result.supported());
        assertEquals(List.of(), result.issues());
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    void identifiesModelsAfterCommentsAndProcessingInstructions(String language) {
        String label = "en".equals(language) ? "Source" : "Źródło";
        String model = "<!--" + label + "--><?export retain?>" + DrawioExamples.model(
            "<mxCell id=\"a\" target=\"absent\"/>"
        );
        String svg = "<svg content=\"" + model.replace("<", "&lt;").replace("\"", "&quot;") + "\"/>";
        DrawioAssessment result = new DrawioAsset(SVG_FORMAT, new DrawioBudget()).assessed(
            svg.getBytes(StandardCharsets.UTF_8)
        );
        assertEquals(List.of("DrawioReference"), result.issues().stream().map(DrawioIssue::rule).toList());
    }

    @Test
    void readsRawXmlSvgContentWithoutRenderingExternalImagesOrScripts() {
        String model = DrawioExamples.model("<object><label>ż &amp; x</label><mxCell id=\"a\" parent=\"1\"/></object>");
        String svg = "<svg content=\"" + model.replace("&", "&amp;").replace("<", "&lt;").replace("\"", "&quot;")
            + "\"><image href=\"https://example.invalid/never-fetch\"/><script>throw 'never execute';</script></svg>";
        DrawioAssessment result = new DrawioAsset(SVG_FORMAT, new DrawioBudget()).assessed(
            svg.getBytes(StandardCharsets.UTF_8)
        );
        assertTrue(result.supported());
        assertEquals(List.of(), result.issues());
    }

    @Test
    void refusesMalformedSvgBeforeClaimingAnEmbeddedSourceDefect() {
        assertThrows(
            FailedRunException.class, () -> new DrawioAsset(SVG_FORMAT, new DrawioBudget())
                .assessed("<svg".getBytes(StandardCharsets.UTF_8))
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"%3Cmxfile%GG", "%3CmxGraphModel%GG"})
    void reportsInvalidUriEncodingOnlyAfterRecognizingSource(String encoded) {
        String svg = "<svg content=\"" + encoded + "\"/>";
        DrawioAssessment result = new DrawioAsset(SVG_FORMAT, new DrawioBudget()).assessed(
            svg.getBytes(StandardCharsets.UTF_8)
        );
        assertEquals(List.of("DrawioParse"), result.issues().stream().map(DrawioIssue::rule).toList());
    }

    @Test
    void refusesUnidentifiableEncodingWithoutInventingADiagramDefect() {
        String svg = "<svg content=\"%3Cunknown%GG\"/>";
        assertThrows(
            FailedRunException.class, () -> new DrawioAsset(SVG_FORMAT, new DrawioBudget())
                .assessed(svg.getBytes(StandardCharsets.UTF_8))
        );
    }

    @Test
    void refusesDocumentTypesInSvgModelContent() {
        String svg = "<svg content=\"&lt;!DOCTYPE mxGraphModel>&lt;mxGraphModel/>\"/>";
        assertThrows(
            FailedRunException.class, () -> new DrawioAsset(SVG_FORMAT, new DrawioBudget())
                .assessed(svg.getBytes(StandardCharsets.UTF_8))
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"wrong-header", "header-length", "missing-data", "end-length", "missing-end"}
    )
    @SneakyThrows
    void rejectsMalformedPngFramingAroundRecognizedSource(String kind) {
        byte[] png = Files.readAllBytes(PNG);
        List<byte[]> chunks = chunks(png);
        switch (kind) {
            case "wrong-header" -> chunks.set(0, chunk("ABCD", new byte[0]));
            case "header-length" -> chunks.set(0, chunk("IHDR", new byte[1]));
            case "missing-data" -> chunks.remove(chunks.size() - 2);
            case "end-length" -> chunks.set(chunks.size() - 1, chunk("IEND", new byte[1]));
            case "missing-end" -> chunks.removeLast();
            case null, default -> throw new IllegalArgumentException(kind);
        }
        byte[] payload = joined(
            Arrays.copyOf(png, SIGNATURE), chunks.stream().reduce(DrawioContainersTest::joined).orElseThrow()
        );
        DrawioAssessment result = new DrawioAsset(PNG_FORMAT, new DrawioBudget()).assessed(payload);
        assertEquals(List.of("DrawioParse"), result.issues().stream().map(DrawioIssue::rule).toList());
    }

    @Test
    @SneakyThrows
    void rejectsMultiplePngEndChunks() {
        byte[] png = Files.readAllBytes(PNG);
        List<byte[]> chunks = chunks(png);
        chunks.add(chunks.getLast());
        byte[] payload = joined(
            Arrays.copyOf(png, SIGNATURE),
            chunks.stream().reduce(DrawioContainersTest::joined).orElseThrow()
        );
        DrawioAssessment result = new DrawioAsset(PNG_FORMAT, new DrawioBudget()).assessed(payload);
        assertEquals(List.of("DrawioParse"), result.issues().stream().map(DrawioIssue::rule).toList());
    }

    @ParameterizedTest
    @ValueSource(ints = {8, 9, 16})
    @SneakyThrows
    void refusesTruncatedPngBeforeAnySourceWasIdentified(int retained) {
        byte[] truncated = Arrays.copyOf(Files.readAllBytes(PNG), retained);
        assertThrows(
            FailedRunException.class, () -> new DrawioAsset(PNG_FORMAT, new DrawioBudget()).assessed(truncated)
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"short", "other-key"})
    @SneakyThrows
    void distinguishesIncompleteModelMetadataFromUnrelatedText(String kind) {
        byte[] content = ("short".equals(kind) ? "mxGraphModel\0" : "other\0\0content").getBytes(
            StandardCharsets.ISO_8859_1
        );
        byte[] png = withModel(Files.readAllBytes(PNG), chunk("zTXt", content));
        DrawioAssessment result = new DrawioAsset(PNG_FORMAT, new DrawioBudget()).assessed(png);
        List<String> expected = "short".equals(kind) ? List.of("DrawioParse") : List.of();
        assertEquals(expected, result.issues().stream().map(DrawioIssue::rule).toList());
    }

    private static List<byte[]> chunks(byte[] png) {
        List<byte[]> chunks = new ArrayList<>();
        ByteBuffer buffer = ByteBuffer.wrap(png).position(SIGNATURE);
        while (buffer.hasRemaining()) {
            int start = buffer.position();
            int length = buffer.getInt() + FRAMING;
            chunks.add(Arrays.copyOfRange(png, start, start + length));
            buffer.position(start + length);
        }
        return chunks;
    }

    private static byte[] withModel(byte[] png, byte[] replacement) {
        int start = SIGNATURE + HEADER;
        int length = ByteBuffer.wrap(png, start, Integer.BYTES).getInt() + FRAMING;
        return joined(
            joined(Arrays.copyOf(png, start), replacement), Arrays.copyOfRange(png, start + length, png.length)
        );
    }

    private static byte[] chunk(String type, byte[] content) {
        byte[] name = type.getBytes(StandardCharsets.ISO_8859_1);
        CRC32 checksum = new CRC32();
        checksum.update(name);
        checksum.update(content);
        return ByteBuffer.allocate(content.length + FRAMING).putInt(content.length).put(name).put(content)
            .putInt((int) checksum.getValue()).array();
    }

    private static byte[] joined(byte[] first, byte[] second) {
        return ByteBuffer.allocate(first.length + second.length).put(first).put(second).array();
    }
}
