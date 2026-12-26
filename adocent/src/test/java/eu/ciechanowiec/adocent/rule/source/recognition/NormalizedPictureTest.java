package eu.ciechanowiec.adocent.rule.source.recognition;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.Color;
import java.awt.image.BufferedImage;
import org.junit.jupiter.api.Test;

/**
 * A picture of any size comes out with its longer side at the length the models read, a strip
 * comes out padded to a height a line is found at, and a transparent picture comes out on white.
 */
class NormalizedPictureTest {

    private static final int SCREEN_WIDTH = 1920;

    private static final int SCREEN_HEIGHT = 929;

    private static final int SCREEN_NORMALIZED_HEIGHT = 967;

    private static final int CARD_WIDTH = 1146;

    private static final int CARD_HEIGHT = 474;

    private static final int CARD_NORMALIZED_HEIGHT = 827;

    private static final int STRIP_WIDTH = 1173;

    private static final int STRIP_HEIGHT = 40;

    private static final int STRIP_NORMALIZED_HEIGHT = 497;

    private static final int SMALL = 10;

    @Test
    void resamplesAWideScreenshotToTheLongerSide() {
        NormalizedPicture normalized = NormalizedPicture.of(blank(SCREEN_WIDTH, SCREEN_HEIGHT));
        assertEquals(NormalizedPicture.LONGER_SIDE, normalized.width());
        assertEquals(SCREEN_NORMALIZED_HEIGHT, normalized.height());
    }

    @Test
    void resamplesASmallCardUpToTheLongerSide() {
        NormalizedPicture normalized = NormalizedPicture.of(blank(CARD_WIDTH, CARD_HEIGHT));
        assertEquals(NormalizedPicture.LONGER_SIDE, normalized.width());
        assertEquals(CARD_NORMALIZED_HEIGHT, normalized.height());
    }

    @Test
    void padsAStripToTheHeightALineIsFoundAt() {
        NormalizedPicture normalized = NormalizedPicture.of(blank(STRIP_WIDTH, STRIP_HEIGHT));
        assertEquals(STRIP_NORMALIZED_HEIGHT, normalized.height());
    }

    @Test
    void drawsATransparentPictureOnWhite() {
        BufferedImage transparent = new BufferedImage(SMALL, SMALL, BufferedImage.TYPE_INT_ARGB);
        NormalizedPicture normalized = NormalizedPicture.of(transparent);
        assertEquals(Color.WHITE.getRGB(), normalized.picture().getRGB(0, 0));
    }

    private static BufferedImage blank(int width, int height) {
        return new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
    }
}
