package eu.ciechanowiec.adocent.rule.source.recognition;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.Color;
import java.awt.image.BufferedImage;
import org.junit.jupiter.api.Test;

/**
 * A line is cut out at its place, and a line set from top to bottom is turned so that its top
 * becomes its left.
 */
class LineCropTest {

    private static final int SIDE = 100;

    private static final TextBox WIDE = new TextBox(10, 20, 49, 29);

    private static final TextBox TALL = new TextBox(10, 20, 19, 49);

    private static final int MARK_COLUMN = 12;

    private static final int MARK_ROW = 22;

    @Test
    void cutsAWideLineOutAtItsPlace() {
        BufferedImage cut = new LineCrop(marked(), WIDE).cropped();
        assertEquals(WIDE.width(), cut.getWidth());
        assertEquals(Color.RED.getRGB(), cut.getRGB(MARK_COLUMN - WIDE.left(), MARK_ROW - WIDE.top()));
    }

    @Test
    void turnsATallLineSoThatItsTopBecomesItsLeft() {
        BufferedImage cut = new LineCrop(marked(), TALL).cropped();
        assertEquals(TALL.height(), cut.getWidth());
        assertEquals(
            Color.RED.getRGB(), cut.getRGB(MARK_ROW - TALL.top(), TALL.width() - 1 - (MARK_COLUMN - TALL.left()))
        );
    }

    private static NormalizedPicture marked() {
        BufferedImage picture = new BufferedImage(SIDE, SIDE, BufferedImage.TYPE_INT_RGB);
        picture.setRGB(MARK_COLUMN, MARK_ROW, Color.RED.getRGB());
        return new NormalizedPicture(picture, picture);
    }
}
