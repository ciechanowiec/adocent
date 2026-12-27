package eu.ciechanowiec.adocent.rule.source.recognition;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.resource.CarriedResource;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;

/**
 * What the models read in a drawn line: a percentage keeps its decimal point and its sign, a path
 * keeps its slashes, a Polish line keeps its diacritics, and a blank picture yields nothing.
 */
class RecognitionTest {

    private static final String FIGURES = "Requests 2.41M 58.37%";

    private static final String PATH = "/var/log/nginx/2027/03/access";

    private static final String POLISH = "Zażółć gęślą jaźń";

    /*
     * Fonts of adocent itself. A font the machine picks for a family can draw a diacritic too faintly to be
     * read, so the reading would depend on what the machine has installed.
     */
    private static final String SERIF = "/embedded/conversion/SourceSerif4-Regular.ttf";

    private static final String MONOSPACED = "/embedded/conversion/SourceCodePro-Regular.ttf";

    private static final int WIDTH = 1000;

    private static final int HEIGHT = 140;

    private static final int SIZE = 44;

    private static final int LEFT = 30;

    private static final int BASELINE = 95;

    @Test
    void readsAPercentageWithItsDecimalPointAndSign() {
        assertTrue(new Recognition(drawn(FIGURES, SERIF)).said().orElseThrow().rows().contains(FIGURES));
    }

    @Test
    void readsAPathWithItsSlashes() {
        assertTrue(new Recognition(drawn(PATH, MONOSPACED)).said().orElseThrow().rows().contains(PATH));
    }

    @Test
    void readsAPolishLineWithItsDiacritics() {
        assertTrue(new Recognition(drawn(POLISH, SERIF)).said().orElseThrow().rows().contains(POLISH));
    }

    @Test
    void readsEachCellOfATableWithoutTheCellBesideIt() {
        RecognizedText read = new Recognition(table()).said().orElseThrow();
        assertTrue(read.columns().orElseThrow().contains("Water the garden\non dry evenings"), read.toString());
        assertFalse(read.rows().contains("Water the garden\non dry evenings"), read.toString());
    }

    @Test
    void readsNothingInABlankPicture() {
        assertTrue(new Recognition(new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB)).said().isEmpty());
    }

    private static BufferedImage table() {
        BufferedImage canvas = new BufferedImage(WIDTH, HEIGHT * 2, BufferedImage.TYPE_INT_RGB);
        Graphics2D brush = canvas.createGraphics();
        brush.setColor(Color.WHITE);
        brush.fillRect(0, 0, WIDTH, HEIGHT * 2);
        brush.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        brush.setColor(Color.BLACK);
        brush.setFont(carried(SERIF));
        brush.drawString("Green beans", LEFT, BASELINE);
        brush.drawString("Water the garden", WIDTH / 2, BASELINE);
        brush.drawString("and carrots", LEFT, BASELINE + HEIGHT / 2);
        brush.drawString("on dry evenings", WIDTH / 2, BASELINE + HEIGHT / 2);
        brush.dispose();
        return canvas;
    }

    private static BufferedImage drawn(String line, String font) {
        BufferedImage canvas = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D brush = canvas.createGraphics();
        brush.setColor(Color.WHITE);
        brush.fillRect(0, 0, WIDTH, HEIGHT);
        brush.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        brush.setColor(Color.BLACK);
        brush.setFont(carried(font));
        brush.drawString(line, LEFT, BASELINE);
        brush.dispose();
        return canvas;
    }

    @SneakyThrows
    private static Font carried(String font) {
        return Font.createFont(Font.TRUETYPE_FONT, new ByteArrayInputStream(new CarriedResource(font).bytes()))
            .deriveFont((float) SIZE);
    }
}
