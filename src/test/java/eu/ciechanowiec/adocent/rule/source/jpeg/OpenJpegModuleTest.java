package eu.ciechanowiec.adocent.rule.source.jpeg;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.cos.COSStream;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * What the JPEG 2000 decoder adocent carries reads out of every form of the format it converts, out of
 * the pictures of the PDF corpus, and out of data that holds no picture it can read.
 *
 * <p>The forms are the fixtures the tests read, each one colour, with the colour its provenance states.
 * The pictures of the corpus are held to the size the document states for each of them, which the
 * document records apart from the picture itself.
 */
class OpenJpegModuleTest {

    private static final Path CORPUS = Path.of("src", "test", "resources", "pdf-corpus");

    private static final int CORNER = 3;

    private static final String MODULE = "/wasm/openjpeg.wasm";

    private static final String ABSENT_MODULE = "/wasm/absent.wasm";

    private static final String BUILT_DIGEST = "7f8e35c7f4ffe13ec1f2182860002f32453862a5e2e196eae549a54d37f5bf3e";

    private static final String ALTERED_DIGEST = "0".repeat(64);

    private static final String OUT_OF_MEMORY = "no memory left";

    private static final int SIZE_AT = 8;

    private static final int TILE_SIZE_AT = 24;

    private static final int HUGE = 60_000;

    private static final int BYTE = 0xFF;

    private static final int SHIFT = 8;

    @ParameterizedTest
    @CsvSource(
        {
            "ycc-420.pdf, 16, 16, '201 49 100'",
            "gray-16bit.pdf, 4, 4, '171'",
            "rgb-alpha.pdf, 8, 8, '10 200 30 127'",
            "gray-alpha.pdf, 8, 8, '100 63'",
            "cmyk.pdf, 8, 8, '255 0 255'"
        }
    )
    @SneakyThrows
    void decodesEveryFormOfTheFormatToItsColour(String fixture, int width, int height, String colour) {
        BufferedImage image = decoded(Jpeg2000Fixtures.stored(fixture));
        int[] expected = Arrays.stream(colour.split(" ")).mapToInt(Integer::parseInt).toArray();
        assertEquals(List.of(width, height), List.of(image.getWidth(), image.getHeight()));
        assertArrayEquals(expected, image.getRaster().getPixel(CORNER, CORNER, new int[expected.length]));
        assertEquals(expected.length, image.getRaster().getNumBands());
    }

    @ParameterizedTest
    @MethodSource("corpusPictures")
    @SneakyThrows
    void decodesEveryPictureOfTheCorpusAtTheSizeItsDocumentStates(String document) {
        try (PDDocument loaded = Loader.loadPDF(CORPUS.resolve(document).toFile())) {
            List<COSStream> pictures = Jpeg2000Fixtures.pictures(loaded);
            assertFalse(pictures.isEmpty(), document);
            List<List<Integer>> stated = pictures.stream()
                .map(picture -> List.of(picture.getInt(COSName.WIDTH), picture.getInt(COSName.HEIGHT)))
                .toList();
            List<List<Integer>> read = pictures.stream()
                .map(picture -> decoded(Jpeg2000Fixtures.raw(picture)))
                .map(image -> List.of(image.getWidth(), image.getHeight()))
                .toList();
            assertEquals(stated, read, document);
        }
    }

    @Test
    void refusesDataTooShortToBeAPicture() {
        assertThrows(IOException.class, () -> decoded(new byte[] {0, 0, 0, 1, 2}));
    }

    @Test
    @SneakyThrows
    void refusesATruncatedPicture() {
        byte[] whole = Jpeg2000Fixtures.stored("rgb-alpha.pdf");
        assertThrows(IOException.class, () -> decoded(Arrays.copyOf(whole, whole.length / 2)));
    }

    @Test
    @SneakyThrows
    void refusesAFileWhoseSignatureOpensNoPicture() {
        byte[] whole = Jpeg2000Fixtures.stored("rgb-alpha.pdf");
        byte[] scrambled = Arrays.copyOf(whole, whole.length);
        Arrays.fill(scrambled, SIZE_AT * 2, scrambled.length, (byte) BYTE);
        assertThrows(IOException.class, () -> decoded(scrambled));
    }

    /*
     * The codestream is rewritten to state a picture of sixty thousand pixels square in one tile, which
     * takes more memory than the module may grow to, and a later picture still decodes in full.
     */
    @Test
    @SneakyThrows
    void refusesAPictureLargerThanItsMemoryAndStillDecodesTheNextOne() {
        byte[] codestream = Jpeg2000Fixtures.stored("gray-16bit.pdf");
        byte[] huge = Arrays.copyOf(codestream, codestream.length);
        enlarged(huge, SIZE_AT);
        enlarged(huge, SIZE_AT + Integer.BYTES);
        enlarged(huge, TILE_SIZE_AT);
        enlarged(huge, TILE_SIZE_AT + Integer.BYTES);
        assertThrows(IOException.class, () -> decoded(huge));
        assertEquals(4, decoded(codestream).getWidth());
    }

    @Test
    @SneakyThrows
    void sharesTheDecodedSamplesWithTheImageRatherThanCopyingThem() {
        BufferedImage image = decoded(Jpeg2000Fixtures.stored("ycc-420.pdf"));
        image.getRaster().setPixel(0, 0, new int[] {1, 2, 3});
        assertArrayEquals(new int[] {1, 2, 3}, image.getRaster().getPixel(0, 0, new int[CORNER]));
        assertTrue(image.getColorModel().getColorSpace().isCS_sRGB());
    }

    private static Stream<String> corpusPictures() {
        return Stream.of(
            "derived-image-only-alice-1911.pdf", "scan-en-1894-alice-jpx.pdf", "pmc-2015-gms-review-cc-by-sa.pdf"
        );
    }

    @SneakyThrows
    private static BufferedImage decoded(byte[] data) {
        return OpenJpegModule.installed().decoded(data).image();
    }

    /*
     * Writes the oversized dimension as a big-endian 32-bit value, as the image and tile size marker
     * states its sizes.
     */
    private static void enlarged(byte[] codestream, int at) {
        for (int index = 0; index < Integer.BYTES; index++) {
            codestream[at + index] = (byte) (HUGE >>> (SHIFT * (Integer.BYTES - 1 - index)) & BYTE);
        }
    }

    @Test
    void refusesAModuleThatDiffersFromTheOneItWasBuiltWith() {
        FailedRunException refused = assertThrows(
            FailedRunException.class, () -> OpenJpegModule.read(MODULE, ALTERED_DIGEST)
        );
        assertEquals(
            "The adocent JAR carries %s with the digest %s rather than %s".formatted(
                MODULE, BUILT_DIGEST, ALTERED_DIGEST
            ),
            refused.getMessage()
        );
    }

    @Test
    void refusesAModuleThatIsMissing() {
        FailedRunException refused = assertThrows(
            FailedRunException.class, () -> OpenJpegModule.read(ABSENT_MODULE, BUILT_DIGEST)
        );
        assertEquals("The adocent JAR carries no resource %s".formatted(ABSENT_MODULE), refused.getMessage());
    }

    @Test
    void takesAnAddressAndRefusesTheAddressZero() {
        assertDoesNotThrow(() -> assertEquals(SIZE_AT, OpenJpegModule.located(SIZE_AT, OUT_OF_MEMORY)));
        IOException refused = assertThrows(IOException.class, () -> OpenJpegModule.located(0, OUT_OF_MEMORY));
        assertEquals(OUT_OF_MEMORY, refused.getMessage());
    }
}
