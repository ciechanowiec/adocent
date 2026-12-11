package eu.ciechanowiec.adocent.rule.source.jpeg;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/**
 * Which pixels a part of a picture takes: the whole picture as it is, a region, and every second pixel.
 *
 * <p>The picture numbers its pixels, so a pixel taken names where it was taken from.
 */
class PictureSectionTest {

    private static final int SIDE = 4;

    private static final BufferedImage NUMBERED = numbered();

    private static final List<Integer> MIDDLE_OF_THE_LOWER_HALF = List.of(9, 10, 13, 14);

    private static final List<Integer> EVERY_SECOND = List.of(0, 2, 8, 10);

    @Test
    void answersThePictureItselfForAllOfIt() {
        assertSame(NUMBERED, new PictureSection(new Rectangle(SIDE, SIDE), 1, 1).of(NUMBERED));
    }

    @Test
    void takesTheRegionItNames() {
        BufferedImage part = new PictureSection(new Rectangle(1, 2, 2, 2), 1, 1).of(NUMBERED);
        assertEquals(MIDDLE_OF_THE_LOWER_HALF, numbers(part));
    }

    @Test
    void takesEverySecondPixelAcrossAndDown() {
        BufferedImage part = new PictureSection(new Rectangle(SIDE, SIDE), 2, 2).of(NUMBERED);
        assertEquals(EVERY_SECOND, numbers(part));
    }

    private static BufferedImage numbered() {
        BufferedImage picture = new BufferedImage(SIDE, SIDE, BufferedImage.TYPE_BYTE_GRAY);
        IntStream.range(0, SIDE * SIDE).forEach(at -> picture.getRaster().setSample(at % SIDE, at / SIDE, 0, at));
        return picture;
    }

    private static List<Integer> numbers(BufferedImage picture) {
        return IntStream.range(0, picture.getWidth() * picture.getHeight())
            .mapToObj(at -> picture.getRaster().getSample(at % picture.getWidth(), at / picture.getWidth(), 0))
            .toList();
    }
}
