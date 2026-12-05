package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import lombok.SneakyThrows;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Which documents hold a picture stored as JPEG 2000, and that a document holding none is let through
 * where no such picture can be decoded.
 *
 * <p>The documents are scans of the PDF corpus and the test resources: two books whose page pictures are
 * stored as JPEG 2000, one stored as JPEG, a statute stored as CCITT fax, and a document with a text
 * layer whose figures are stored as JPEG 2000.
 */
class Jpeg2000DecodingTest {

    private static final Path CORPUS = Path.of("src", "test", "resources", "pdf-corpus");

    private static final Path STATUTE = Path.of("src", "test", "resources", "sources", "scanned-statute-1919.pdf");

    @ParameterizedTest
    @CsvSource(
        {
            "derived-image-only-alice-1911.pdf, true",
            "scan-en-1894-alice-jpx.pdf, true",
            "pmc-2015-gms-review-cc-by-sa.pdf, true",
            "derived-image-only-white-nights.pdf, false",
            "scan-pl-1919-statute-ccitt.pdf, false"
        }
    )
    @SneakyThrows
    void tellsWhetherADocumentHoldsAPictureStoredAsJpeg2000(String document, boolean held) {
        try (PDDocument loaded = Loader.loadPDF(CORPUS.resolve(document).toFile())) {
            assertEquals(held, Jpeg2000Decoding.held(loaded));
        }
    }

    @Test
    @SneakyThrows
    void letsADocumentHoldingNoSuchPictureThroughWhereNoneCanBeDecoded() {
        try (PDDocument loaded = Loader.loadPDF(STATUTE.toFile())) {
            assertDoesNotThrow(() -> new Jpeg2000Decoding(false).check(loaded, STATUTE));
        }
    }
}
