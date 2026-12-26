package eu.ciechanowiec.adocent.rule.source.recognition;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.model.Tensor;
import java.awt.image.BufferedImage;
import org.junit.jupiter.api.Test;

/**
 * A short line is read at the least width with blank space on its right, and a long one at the
 * width that keeps its letters in proportion.
 */
class ReaderInputTest {

    private static final int HEIGHT = 48;

    private static final int SHORT = 96;

    private static final int LONG = 960;

    private static final long[] SHORT_SHAPE = {1, 3, 48, 320};

    private static final long[] LONG_SHAPE = {1, 3, 48, 960};

    private static final int LAST_COLUMN = 319;

    private static final float BLANK = 0.0F;

    private static final float EXACT = 0.0F;

    @Test
    void readsAShortLineAtTheLeastWidthWithBlankSpaceOnTheRight() {
        Tensor tensor = new ReaderInput(new BufferedImage(SHORT, HEIGHT, BufferedImage.TYPE_INT_RGB)).tensor();
        assertArrayEquals(SHORT_SHAPE, tensor.shape());
        assertEquals(BLANK, tensor.at(LAST_COLUMN), EXACT);
    }

    @Test
    void readsALongLineAtTheWidthThatKeepsItsProportion() {
        Tensor tensor = new ReaderInput(new BufferedImage(LONG, HEIGHT, BufferedImage.TYPE_INT_RGB)).tensor();
        assertArrayEquals(LONG_SHAPE, tensor.shape());
    }
}
