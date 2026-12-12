package eu.ciechanowiec.adocent.convert.pdf;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import eu.ciechanowiec.adocent.config.FootnotePlacement;
import java.nio.file.Path;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import tools.jackson.databind.JsonNode;

/**
 * Compression checked on the page streams of an exported document.
 */
class PdfCompressionTest {

    @ParameterizedTest
    @EnumSource(FootnotePlacement.class)
    void compressesEveryPageWithBothFootnotePlacements(FootnotePlacement placement, @TempDir Path root) {
        JsonNode result = new FootnoteEvidence(root).rendered(
            "= Compressed\n:!compress:\n\nClaim.footnote:[Supporting evidence.]\n\n<<<\n\nFinal page.\n",
            placement
        );
        assertFalse(result.get("pages").isEmpty());
        result.get("pages").valueStream().forEach(PdfCompressionTest::assertCompressed);
    }

    private static void assertCompressed(JsonNode page) {
        assertFalse(page.get("filters").isEmpty());
        page.get("filters").valueStream().forEach(filter -> assertEquals("FlateDecode", filter.asString()));
    }
}
