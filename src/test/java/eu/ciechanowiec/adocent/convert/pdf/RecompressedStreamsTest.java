package eu.ciechanowiec.adocent.convert.pdf;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import lombok.SneakyThrows;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.common.PDStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Streams deflated side by side, each of which comes out as it would come out alone.
 */
class RecompressedStreamsTest {

    private static final int COUNT = 25;

    /*
     * A batch of one byte holds one stream, one of 500 bytes a few of them, and the largest all of them.
     */
    @ParameterizedTest
    @ValueSource(longs = {1, 500, 1L << 20})
    @SneakyThrows
    void writesEveryStreamInItsOwnPlaceHoweverTheyAreBatched(long batch) {
        try (PDDocument document = new PDDocument()) {
            List<PDStream> streams = IntStream.range(0, COUNT)
                .mapToObj(at -> stream(document, content(at), COSName.ASCII_HEX_DECODE)).toList();
            new RecompressedStreams(
                streams.stream().flatMap(stream -> taken(stream).stream()).toList(), batch
            ).deflated();
            for (int at = 0; at < COUNT; at += 1) {
                assertEquals(List.of(COSName.FLATE_DECODE), streams.get(at).getFilters());
                assertArrayEquals(RecompressedStream.deflated(content(at)), stored(streams.get(at)));
            }
        }
    }

    @Test
    @SneakyThrows
    void takesNoStreamThatDeflatingWouldChange() {
        try (PDDocument document = new PDDocument()) {
            PDStream metadata = stream(document, content(1), COSName.FLATE_DECODE);
            metadata.getCOSObject().setItem(COSName.TYPE, COSName.METADATA);
            PDStream picture = new PDStream(document);
            picture.getCOSObject().setItem(COSName.FILTER, COSName.DCT_DECODE);
            assertEquals(Optional.empty(), taken(metadata));
            assertEquals(Optional.empty(), taken(picture));
            assertEquals(Optional.empty(), RecompressedStream.of(COSName.FILTER));
        }
    }

    private static Optional<RecompressedStream> taken(PDStream stream) {
        return RecompressedStream.of(stream.getCOSObject());
    }

    @SneakyThrows
    private static PDStream stream(PDDocument document, byte[] content, COSName filter) {
        return new PDStream(document, new ByteArrayInputStream(content), filter);
    }

    private static byte[] content(int at) {
        return "Stream %d holds this text. ".formatted(at).repeat(at + 1).getBytes(StandardCharsets.UTF_8);
    }

    @SneakyThrows
    private static byte[] stored(PDStream stream) {
        try (InputStream input = stream.getCOSObject().createRawInputStream()) {
            return input.readAllBytes();
        }
    }
}
