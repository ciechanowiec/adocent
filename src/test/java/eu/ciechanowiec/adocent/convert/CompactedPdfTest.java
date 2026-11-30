package eu.ciechanowiec.adocent.convert;

import static eu.ciechanowiec.adocent.convert.CompactionEvidence.COMPACTED;
import static eu.ciechanowiec.adocent.convert.CompactionEvidence.PAGES;
import static eu.ciechanowiec.adocent.convert.CompactionEvidence.RAW;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.config.FootnotePlacement;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import tools.jackson.databind.JsonNode;

/**
 * The recompression that finishes a PDF export, compared with the rendering it starts from.
 *
 * <p>The real qpdf writes the rendering again here, and everything a reader of either file sees is read
 * back from both: the pixels of every picture, the stored bytes of a JPEG picture, the text, the links,
 * the bookmarks and the description of the document.
 */
class CompactedPdfTest {

    private static final String JPEG = "DCTDecode";

    @ParameterizedTest
    @EnumSource(FootnotePlacement.class)
    void decodesEveryPictureToTheSamePixels(FootnotePlacement placement, @TempDir Path root) {
        JsonNode evidence = new CompactionEvidence(root).compared(placement);
        List<String> before = seen(evidence.get(RAW));
        assertEquals(3, before.size(), before.toString());
        assertEquals(before, seen(evidence.get(COMPACTED)));
    }

    @Test
    void keepsTheStoredBytesOfAJpegPicture(@TempDir Path root) {
        JsonNode evidence = new CompactionEvidence(root).compared(FootnotePlacement.FLOATING);
        assertEquals(stored(evidence.get(RAW)), stored(evidence.get(COMPACTED)));
    }

    @Test
    void storesAPictureSavedWithoutCompressionInFewerBytes(@TempDir Path root) {
        JsonNode evidence = new CompactionEvidence(root).compared(FootnotePlacement.FLOATING);
        long before = diagram(evidence.get(RAW)).get("length").asLong();
        long after = diagram(evidence.get(COMPACTED)).get("length").asLong();
        assertTrue(after < before, "%d bytes became %d".formatted(before, after));
        assertTrue(size(root.resolve(COMPACTED)) < size(root.resolve(RAW)));
    }

    @ParameterizedTest
    @EnumSource(FootnotePlacement.class)
    void keepsTextLinksBookmarksAndDescription(FootnotePlacement placement, @TempDir Path root) {
        JsonNode evidence = new CompactionEvidence(root).compared(placement);
        JsonNode after = evidence.get(COMPACTED);
        assertEquals(described(evidence.get(RAW)), described(after));
        assertEquals(visible(evidence.get(RAW)), visible(after));
        assertEquals("Compacted Pictures", after.get("title").asString());
        assertEquals("", after.get("producer").asString());
        assertTrue(after.get("outline").toString().contains("Bands"), after.get("outline").toString());
        assertTrue(after.get(PAGES).toString().contains("https://example.org"), after.get(PAGES).toString());
    }

    @Test
    void declaresPdfOnePointFiveAndPacksItsDictionariesIntoObjectStreams(@TempDir Path root) {
        new CompactionEvidence(root).compared(FootnotePlacement.END);
        String after = latin(root.resolve(COMPACTED));
        assertTrue(after.startsWith("%PDF-1.5"), after.substring(0, "%PDF-1.5".length()));
        assertTrue(after.contains("/ObjStm"));
        assertFalse(latin(root.resolve(RAW)).contains("/ObjStm"));
    }

    @Test
    void writesTheSameBytesEachTimeItCompactsTheSameRendering(@TempDir Path root) {
        new CompactionEvidence(root).compared(FootnotePlacement.END);
        Path again = root.resolve("again.out");
        new CompactedPdf(CompactionEvidence.copying(root.resolve(RAW)), new QpdfCommand()).into(again);
        assertArrayEquals(bytes(root.resolve(COMPACTED)), bytes(again));
    }

    private static List<String> seen(JsonNode pdf) {
        return CompactionEvidence.pictures(pdf).stream().map(CompactionEvidence::seen).toList();
    }

    private static JsonNode diagram(JsonNode pdf) {
        return CompactionEvidence.pictures(pdf).stream()
            .filter(picture -> picture.get("width").asInt() == DrawnPictures.DIAGRAM_WIDTH)
            .findFirst()
            .orElseThrow();
    }

    private static String stored(JsonNode pdf) {
        return CompactionEvidence.pictures(pdf).stream()
            .filter(picture -> picture.get("filter").toString().contains(JPEG))
            .findFirst()
            .orElseThrow()
            .get("stored")
            .asString();
    }

    /*
     * The description of the document and the structures a reader navigates it by.
     */
    private static List<JsonNode> described(JsonNode pdf) {
        return List.of(pdf.get("title"), pdf.get("producer"), pdf.get("outline"), pdf.get("destinations"));
    }

    /*
     * The text and the links of every page, in page order.
     */
    private static List<String> visible(JsonNode pdf) {
        return pdf.get(PAGES).valueStream().map(page -> page.get("text") + "|" + page.get("links")).toList();
    }

    @SneakyThrows
    private static String latin(Path file) {
        return Files.readString(file, StandardCharsets.ISO_8859_1);
    }

    @SneakyThrows
    private static byte[] bytes(Path file) {
        return Files.readAllBytes(file);
    }

    @SneakyThrows
    private static long size(Path file) {
        return Files.size(file);
    }
}
