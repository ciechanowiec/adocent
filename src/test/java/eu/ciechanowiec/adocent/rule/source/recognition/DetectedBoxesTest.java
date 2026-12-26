package eu.ciechanowiec.adocent.rule.source.recognition;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.model.Tensor;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * A patch of sure ink on the map comes out as one line widened by its margin and placed on the
 * picture, a speck too small to hold a letter is passed over, and so is a patch the detector was
 * unsure about.
 */
class DetectedBoxesTest {

    private static final int PICTURE_SIDE = 64;

    private static final int MAP_SIDE = 736;

    private static final long[] SHAPE = {1, 1, MAP_SIDE, MAP_SIDE};

    private static final TextBox PATCH = new TextBox(80, 100, 399, 199);

    private static final TextBox SPECK = new TextBox(80, 100, 80, 100);

    private static final float SURE = 1.0F;

    private static final float UNSURE = 0.4F;

    private static final TextBox PLACED = new TextBox(2, 3, 40, 23);

    @Test
    void widensAndPlacesAPatchOfSureInk() {
        assertEquals(List.of(PLACED), new DetectedBoxes(map(PATCH, SURE), input()).found());
    }

    @Test
    void passesOverASpeck() {
        assertTrue(new DetectedBoxes(map(SPECK, SURE), input()).found().isEmpty());
    }

    @Test
    void passesOverAPatchTheDetectorWasUnsureAbout() {
        assertTrue(new DetectedBoxes(map(PATCH, UNSURE), input()).found().isEmpty());
    }

    private static DetectorInput input() {
        BufferedImage picture = new BufferedImage(PICTURE_SIDE, PICTURE_SIDE, BufferedImage.TYPE_INT_RGB);
        return new DetectorInput(new NormalizedPicture(picture, picture));
    }

    private static Tensor map(TextBox patch, float ink) {
        float[] values = new float[MAP_SIDE * MAP_SIDE];
        for (int row = patch.top(); row <= patch.bottom(); row += 1) {
            Arrays.fill(values, row * MAP_SIDE + patch.left(), row * MAP_SIDE + patch.right() + 1, ink);
        }
        return new Tensor(values, SHAPE);
    }
}
