package eu.ciechanowiec.adocent.rule.source.recognition;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import org.junit.jupiter.api.Test;

/**
 * What the models read in a drawn line: a percentage keeps its decimal point and its sign, a path
 * keeps its slashes, a Polish line keeps its diacritics, and a blank picture yields nothing.
 */
class RecognitionTest {

    private static final String FIGURES = "Requests 2.41M 58.37%";

    private static final String PATH = "/var/log/nginx/2027/03/access";

    private static final String POLISH = "Zażółć gęślą jaźń";

    private static final int WIDTH = 1000;

    private static final int HEIGHT = 140;

    private static final int SIZE = 44;

    private static final int LEFT = 30;

    private static final int BASELINE = 95;

    @Test
    void readsAPercentageWithItsDecimalPointAndSign() {
        assertTrue(new Recognition(drawn(FIGURES, Font.SANS_SERIF)).said().orElseThrow().contains(FIGURES));
    }

    @Test
    void readsAPathWithItsSlashes() {
        assertTrue(new Recognition(drawn(PATH, Font.MONOSPACED)).said().orElseThrow().contains(PATH));
    }

    @Test
    void readsAPolishLineWithItsDiacritics() {
        assertTrue(new Recognition(drawn(POLISH, Font.SANS_SERIF)).said().orElseThrow().contains(POLISH));
    }

    @Test
    void readsNothingInABlankPicture() {
        assertTrue(new Recognition(new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB)).said().isEmpty());
    }

    private static BufferedImage drawn(String line, String font) {
        BufferedImage canvas = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D brush = canvas.createGraphics();
        brush.setColor(Color.WHITE);
        brush.fillRect(0, 0, WIDTH, HEIGHT);
        brush.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        brush.setColor(Color.BLACK);
        brush.setFont(new Font(font, Font.PLAIN, SIZE));
        brush.drawString(line, LEFT, BASELINE);
        brush.dispose();
        return canvas;
    }
}
