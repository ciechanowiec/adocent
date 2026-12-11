package eu.ciechanowiec.adocent.rule.source.jpeg;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.IntFunction;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Which answers of the decoder hold a picture: a header that states a decoded picture of a size and a
 * channel count it can be, and no other, whose samples are then never asked for.
 */
class Jpeg2000PictureTest {

    @ParameterizedTest
    @CsvSource(
        {
            "0 3 2 1, true",
            "0 3 2 2, true",
            "0 3 2 3, true",
            "0 3 2 4, true",
            "2 3 2 3, false",
            "0 0 2 3, false",
            "0 3 0 3, false",
            "0 -3 2 3, false",
            "0 3 2 0, false",
            "0 3 2 5, false",
            "0 65536 65536 4, false"
        }
    )
    void readsAPictureOnlyFromAHeaderThatStatesOne(String stated, boolean held) {
        List<Integer> header = Arrays.stream(stated.split(" ")).map(Integer::valueOf).toList();
        AtomicBoolean asked = new AtomicBoolean();
        boolean read = Jpeg2000Picture.read(header::get, noted(asked)).isPresent();
        assertEquals(List.of(held, held), List.of(read, asked.get()));
    }

    @ParameterizedTest
    @CsvSource({"1, false, false", "2, true, false", "3, false, true", "4, true, true"})
    void givesAnImageWithOpacityForAnEvenCountAndColourFromThreeChannels(
        int channels, boolean opacity, boolean colour
    ) {
        BufferedImage image = Jpeg2000Picture.read(List.of(0, 2, 2, channels)::get, byte[]::new)
            .orElseThrow()
            .image();
        assertEquals(opacity, image.getColorModel().hasAlpha());
        assertEquals(colour, image.getColorModel().getColorSpace().isCS_sRGB());
        assertEquals(channels, image.getRaster().getNumBands());
        assertFalse(image.isAlphaPremultiplied());
    }

    private static IntFunction<byte[]> noted(AtomicBoolean asked) {
        return length -> {
            asked.set(true);
            return new byte[length];
        };
    }
}
