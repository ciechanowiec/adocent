package eu.ciechanowiec.adocent.convert.pdf;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.stream.IntStream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * The rows of a picture taken apart into colors and opacity, and the pixel data they are read from.
 */
class PngSamplesTest {

    /*
     * Pixels of color, of color in two rows, of gray, of color in sixteen bits and of gray in sixteen bits.
     * Each picture is given as how many pixels a row holds and how many bytes the color and the opacity of a
     * pixel take, and the first byte of each row is its filter.
     */
    @ParameterizedTest
    @CsvSource(
        {
            "2 3 1, 00112233FF445566EE, 00112233445566 00FFEE",
            "2 3 1, 01112233FF445566EE02778899DDAABBCCCC, 0111223344556602778899AABBCC 01FFEE02DDCC",
            "2 1 1, 0411FF22EE, 041122 04FFEE", "1 6 2, 00111122223333FFFE, 00111122223333 00FFFE",
            "1 2 2, 031234FFFE, 031234 03FFFE"
        }
    )
    void takesColorsAndOpacityApartRowByRow(String layout, String rows, String apart) {
        int[] sizes = Arrays.stream(layout.split(" ")).mapToInt(Integer::parseInt).toArray();
        PngSamples samples = new PngSamples(HexFormat.of().parseHex(rows), sizes[0], sizes[1], sizes[2]);
        HexFormat written = HexFormat.of().withUpperCase();
        assertEquals(apart, written.formatHex(samples.colors()) + " " + written.formatHex(samples.opacity()));
    }

    @Test
    @SneakyThrows
    void inflatesThePixelDataOfAPicture() {
        byte[] rows = rows();
        assertArrayEquals(rows, PngSamples.inflated(RecompressedStream.deflated(rows)));
    }

    @Test
    void refusesPixelDataThatEndsEarlyOrIsDamaged() {
        byte[] stored = RecompressedStream.deflated(rows());
        byte[] damaged = stored.clone();
        Arrays.fill(damaged, 0, 2, (byte) 0);
        assertThrows(IOException.class, () -> PngSamples.inflated(Arrays.copyOf(stored, stored.length / 2)));
        assertThrows(IOException.class, () -> PngSamples.inflated(damaged));
    }

    private static byte[] rows() {
        ByteArrayOutputStream rows = new ByteArrayOutputStream();
        IntStream.range(0, 70_000).map(at -> at * at % 251).forEach(rows::write);
        return rows.toByteArray();
    }
}
