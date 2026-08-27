package eu.ciechanowiec.adocent.fixture;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import javax.imageio.ImageIO;
import lombok.SneakyThrows;

/**
 * One picture of a sentence, drawn rather than photographed.
 *
 * <p>The quote check recognizes the text of a picture, and recognition is what the fixtures about
 * pictures exercise, so what the picture is a picture of matters and how it was produced does not.
 * One short line drawn large in a serif face on white is what recognition reads back most reliably,
 * and drawing it here is what lets every picture suffix the extraction table names be covered
 * without carrying a file for each of them.
 *
 * @param format the informal name of the format to write, which is the suffix without its dot
 */
record WrittenImage(String format) {

    private static final int WIDTH = 1000;

    private static final int HEIGHT = 140;

    private static final int SIZE = 44;

    private static final int LEFT = 30;

    private static final int BASELINE = 95;

    /**
     * Draws the sentence of the generated sources as a picture of the suffix the name carries.
     *
     * @param name the name the archived file is stored under, whose suffix picks the format
     * @return the bytes of the picture
     */
    static byte[] bytes(String name) {
        return new WrittenImage(name.substring(name.lastIndexOf('.') + 1)).written();
    }

    @SneakyThrows
    private byte[] written() {
        BufferedImage canvas = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D brush = canvas.createGraphics();
        brush.setColor(Color.WHITE);
        brush.fillRect(0, 0, WIDTH, HEIGHT);
        brush.setRenderingHint(
            RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON
        );
        brush.setColor(Color.BLACK);
        brush.setFont(new Font(Font.SERIF, Font.PLAIN, SIZE));
        brush.drawString(ArchivedText.OPENING, LEFT, BASELINE);
        brush.dispose();
        ByteArrayOutputStream written = new ByteArrayOutputStream();
        ImageIO.write(canvas, this.format(), written);
        return written.toByteArray();
    }
}
