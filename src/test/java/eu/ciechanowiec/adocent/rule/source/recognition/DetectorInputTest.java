package eu.ciechanowiec.adocent.rule.source.recognition;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.model.Tensor;
import java.awt.Color;
import java.awt.image.BufferedImage;
import org.junit.jupiter.api.Test;

/**
 * The block the detector reads has sides rounded to the multiple the model reads, halves going to
 * the even multiple, and holds the colours as blue, green, and red planes scaled to one and centred
 * on zero.
 */
class DetectorInputTest {

    private static final int WIDTH = 2000;

    private static final int HEIGHT = 967;

    private static final long[] SHAPE = {1, 3, 960, 1984};

    private static final int SMALL = 32;

    private static final int PLANES = 3;

    private static final float WHITE = 1.0F;

    private static final float BLACK = -1.0F;

    private static final float EXACT = 0.0F;

    @Test
    void roundsTheSidesToTheMultipleTheModelReadsWithHalvesToEven() {
        BufferedImage picture = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        assertArrayEquals(SHAPE, new DetectorInput(new NormalizedPicture(picture, picture)).tensor().shape());
    }

    @Test
    void foldsAPixelIntoBlueGreenAndRedPlanes() {
        BufferedImage picture = new BufferedImage(SMALL, SMALL, BufferedImage.TYPE_INT_RGB);
        picture.setRGB(0, 0, Color.RED.getRGB());
        Tensor tensor = new DetectorInput(new NormalizedPicture(picture, picture)).tensor();
        int plane = Math.toIntExact(tensor.extent(SHAPE.length - 1) * tensor.extent(SHAPE.length - 1 - 1));
        assertEquals(BLACK, tensor.at(0), EXACT);
        assertEquals(BLACK, tensor.at(plane), EXACT);
        assertEquals(WHITE, tensor.at((PLANES - 1) * plane), EXACT);
    }
}
