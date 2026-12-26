package eu.ciechanowiec.adocent.convert.pdf;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import lombok.SneakyThrows;

/**
 * The three pictures a document about PDF compression shows, drawn rather than carried.
 *
 * <p>Each one takes a different path through the PDF backend. The diagram of flat fills and outlines
 * is a PNG saved with no compression at all, the way a program that favors saving speed over size
 * leaves a picture, and its stored data reaches the PDF as it is. The translucent circle is a PNG the
 * backend splits into colors and a mask, both of which it compresses itself. The bands are a JPEG
 * picture, whose bytes no lossless pass may change.
 *
 * @param directory the directory the pictures are written into
 */
record DrawnPictures(Path directory) {

    /**
     * The name of the diagram.
     */
    static final String DIAGRAM = "diagram.png";

    /**
     * The width of the diagram in pixels, which tells it apart from the other pictures in a PDF.
     */
    static final int DIAGRAM_WIDTH = 1200;

    private static final int DIAGRAM_HEIGHT = 800;

    private static final int BOXES = 6;

    private static final int BOX = 150;

    private static final int PITCH = 190;

    private static final int ARC = 24;

    private static final float STROKE = 3.0F;

    private static final Color FILL = new Color(0xE1EBFA);

    private static final Color OUTLINE = new Color(0x283C5A);

    private static final int CIRCLE = 400;

    private static final Color TRANSLUCENT = new Color(0x80C83C3C, true);

    private static final int BANDS = 6;

    private static final int BAND = 100;

    private static final float SATURATION = 0.5F;

    private static final float BRIGHTNESS = 0.9F;

    /**
     * Writes the diagram, the translucent circle and the bands.
     */
    @SneakyThrows
    void written() {
        uncompressed(diagram(), this.directory().resolve(DIAGRAM));
        uncompressed(circle(), this.directory().resolve("overlay.png"));
        ImageIO.write(bands(), "jpg", this.directory().resolve("bands.jpg").toFile());
    }

    /*
     * Boxes in a row that alternates between two heights, each joined to the one before it.
     */
    private static BufferedImage diagram() {
        BufferedImage canvas = new BufferedImage(DIAGRAM_WIDTH, DIAGRAM_HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D brush = brush(canvas);
        brush.setColor(Color.WHITE);
        brush.fillRect(0, 0, DIAGRAM_WIDTH, DIAGRAM_HEIGHT);
        brush.setStroke(new BasicStroke(STROKE));
        for (int box = 0; box < BOXES; box++) {
            int left = ARC + box * PITCH;
            int top = BOX + box % 2 * 2 * BOX;
            int before = BOX + (box + 1) % 2 * 2 * BOX;
            brush.setColor(FILL);
            brush.fillRoundRect(left, top, BOX, BOX, ARC, ARC);
            brush.setColor(OUTLINE);
            brush.drawRoundRect(left, top, BOX, BOX, ARC, ARC);
            brush.drawLine(left - PITCH + BOX, before + BOX / 2, left, top + BOX / 2);
        }
        brush.dispose();
        return canvas;
    }

    private static BufferedImage circle() {
        BufferedImage canvas = new BufferedImage(CIRCLE, CIRCLE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D brush = brush(canvas);
        brush.setColor(TRANSLUCENT);
        brush.fillOval(ARC, ARC, CIRCLE - 2 * ARC, CIRCLE - 2 * ARC);
        brush.dispose();
        return canvas;
    }

    private static BufferedImage bands() {
        BufferedImage canvas = new BufferedImage(BANDS * BAND, BAND, BufferedImage.TYPE_INT_RGB);
        Graphics2D brush = brush(canvas);
        for (int band = 0; band < BANDS; band++) {
            brush.setColor(Color.getHSBColor((float) band / BANDS, SATURATION, BRIGHTNESS));
            brush.fillRect(band * BAND, 0, BAND, BAND);
        }
        brush.dispose();
        return canvas;
    }

    private static Graphics2D brush(BufferedImage canvas) {
        Graphics2D brush = canvas.createGraphics();
        brush.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        return brush;
    }

    /*
     * Saves a PNG at the highest quality the writer offers, which it reaches by not compressing at all.
     */
    @SneakyThrows
    private static void uncompressed(BufferedImage picture, Path file) {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("png").next();
        ImageWriteParam parameters = writer.getDefaultWriteParam();
        parameters.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        parameters.setCompressionQuality(1.0F);
        try (ImageOutputStream stream = ImageIO.createImageOutputStream(file.toFile())) {
            writer.setOutput(stream);
            writer.write(null, new IIOImage(picture, null, null), parameters);
        } finally {
            writer.dispose();
        }
    }
}
