package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.rule.source.jpeg.Jpeg2000Fixtures;
import eu.ciechanowiec.adocent.rule.source.jpeg.Jpeg2000Reader;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.StreamSupport;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * How the runtime finds the JPEG 2000 decoder adocent carries, which streams the decoder takes as its
 * own, and what it reads when asked for a part of a picture, as PDFBox asks.
 */
class Jpeg2000ReaderSpiTest {

    private static final Path OTHER_FORMAT = Path.of("src", "test", "resources", "sources", "scanned-statute-1919.png");

    private static final int[] MAGENTA = {255, 0, 255};

    private static final List<Integer> SIXTEEN_SQUARE = List.of(16, 16);

    private static final int MARKER = 0xFF;

    private static final byte START_OF_CODESTREAM = 0x4F;

    private static final int OPENING = 12;

    @Test
    void isTheReaderTheRuntimeFindsForTheFormat() {
        Iterable<ImageReader> readers = () -> ImageIO.getImageReadersByFormatName("JPEG2000");
        assertTrue(StreamSupport.stream(readers.spliterator(), false).anyMatch(Jpeg2000Reader.class::isInstance));
    }

    @ParameterizedTest
    @ValueSource(strings = {"ycc-420.pdf", "cmyk.pdf"})
    void takesACodestreamAndAJp2FileAsItsOwn(String fixture) {
        assertTrue(taken(Jpeg2000Fixtures.stored(fixture)));
    }

    @Test
    @SneakyThrows
    void leavesAPictureOfAnotherFormatAlone() {
        assertFalse(taken(Files.readAllBytes(OTHER_FORMAT)));
    }

    @Test
    @SneakyThrows
    void leavesASourceThatIsNoStreamAlone() {
        assertFalse(new Jpeg2000ReaderSpi().canDecodeInput(OTHER_FORMAT));
    }

    @Test
    void leavesAStreamTooShortToOpenAPictureAlone() {
        assertFalse(taken(new byte[] {(byte) MARKER, START_OF_CODESTREAM}));
    }

    @Test
    void leavesAStreamOpeningWithAnotherMarkerAlone() {
        byte[] opening = new byte[OPENING];
        opening[0] = (byte) MARKER;
        assertFalse(taken(opening));
    }

    @Test
    @SneakyThrows
    void readsAPictureThroughTheRuntime() {
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(Jpeg2000Fixtures.stored("cmyk.pdf")));
        assertArrayEquals(MAGENTA, image.getRaster().getPixel(0, 0, new int[MAGENTA.length]));
    }

    @Test
    @SneakyThrows
    void readsThePartOfAPictureItIsAskedFor() {
        try (ImageInputStream stream = memory(Jpeg2000Fixtures.stored("ycc-420.pdf"))) {
            ImageReader reader = new Jpeg2000ReaderSpi().createReaderInstance();
            reader.setInput(stream);
            ImageReadParam asked = reader.getDefaultReadParam();
            asked.setSourceRegion(new Rectangle(2, 4, 10, 6));
            asked.setSourceSubsampling(3, 2, 0, 0);
            BufferedImage part = reader.read(0, asked);
            assertEquals(List.of(4, 3), List.of(part.getWidth(), part.getHeight()));
            assertEquals(SIXTEEN_SQUARE, List.of(reader.getWidth(0), reader.getHeight(0)));
            reader.dispose();
        }
    }

    /*
     * Asks the provider about a stream and checks that asking read nothing out of it.
     */
    @SneakyThrows
    private static boolean taken(byte[] data) {
        try (ImageInputStream stream = memory(data)) {
            boolean own = new Jpeg2000ReaderSpi().canDecodeInput(stream);
            assertEquals(0, stream.getStreamPosition());
            return own;
        }
    }

    @SneakyThrows
    private static ImageInputStream memory(byte[] data) {
        return ImageIO.createImageInputStream(new ByteArrayInputStream(data));
    }
}
