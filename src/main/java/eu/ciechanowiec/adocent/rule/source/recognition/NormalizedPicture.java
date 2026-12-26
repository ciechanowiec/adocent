package eu.ciechanowiec.adocent.rule.source.recognition;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

/**
 * One picture brought to the size and the background the recognition models read best.
 *
 * <p>The detector was proven on pictures whose longer side measures two thousand pixels, and a
 * screenshot or a rendered page is seldom that size, so the picture is resampled to it for the
 * detector, a small one up and a large one down. The lines the detector finds are then cut for the
 * reader out of the picture at its own size, so that a line is resampled once, to the height the
 * reader reads, rather than twice. Both are drawn on white first, because a picture with a
 * transparent background would otherwise be read as text on black. A very low or very wide strip,
 * such as one cropped line of a screen, is padded above and below to the height the models find
 * lines in.
 *
 * @param source  the picture at its own size, on white
 * @param picture the resampled copy the detector reads
 */
record NormalizedPicture(BufferedImage source, BufferedImage picture) {

    static final int LONGER_SIDE = 2000;

    private static final int LEAST_HEIGHT = 30;

    private static final int WIDEST_RATIO = 8;

    private static final int BOTH_SIDES = 2;

    /**
     * Normalizes a picture.
     *
     * @param original the picture as decoded
     * @return the normalized copy
     */
    static NormalizedPicture of(BufferedImage original) {
        BufferedImage source = padded(resampled(original, original.getWidth(), original.getHeight()));
        double factor = (double) LONGER_SIDE / Math.max(source.getWidth(), source.getHeight());
        int width = Math.max(1, (int) Math.floor(source.getWidth() * factor));
        int height = Math.max(1, (int) Math.floor(source.getHeight() * factor));
        return new NormalizedPicture(source, resampled(source, width, height));
    }

    /**
     * Places a line found on the resampled copy back on the picture at its own size.
     *
     * @param box the line on the resampled copy
     * @return the line on the source
     */
    TextBox onSource(TextBox box) {
        double across = (double) this.source().getWidth() / this.width();
        double down = (double) this.source().getHeight() / this.height();
        return new TextBox(
            Math.clamp(Math.round(box.left() * across), 0, this.source().getWidth() - 1),
            Math.clamp(Math.round(box.top() * down), 0, this.source().getHeight() - 1),
            Math.clamp(Math.round(box.right() * across), 0, this.source().getWidth() - 1),
            Math.clamp(Math.round(box.bottom() * down), 0, this.source().getHeight() - 1)
        );
    }

    /**
     * Resamples a picture to a size, drawn on white.
     *
     * @param original the picture
     * @param width    the width to draw at
     * @param height   the height to draw at
     * @return the copy
     */
    static BufferedImage resampled(BufferedImage original, int width, int height) {
        BufferedImage copy = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D brush = copy.createGraphics();
        try {
            brush.setColor(Color.WHITE);
            brush.fillRect(0, 0, width, height);
            brush.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            brush.drawImage(original, 0, 0, width, height, null);
        } finally {
            brush.dispose();
        }
        return copy;
    }

    /*
     * A strip lower than the least height, or wider than the widest ratio of width to height, is
     * padded above and below to twice the height the ratio asks for, so that the line in it is
     * found the way a line on a page is.
     */
    private static BufferedImage padded(BufferedImage copy) {
        int width = copy.getWidth();
        int height = copy.getHeight();
        if (height > LEAST_HEIGHT && width <= height * WIDEST_RATIO) {
            return copy;
        }
        int wanted = Math.max(width / WIDEST_RATIO, LEAST_HEIGHT) * BOTH_SIDES;
        int padding = Math.abs(wanted - height) / BOTH_SIDES;
        BufferedImage strip = new BufferedImage(width, height + padding * BOTH_SIDES, BufferedImage.TYPE_INT_RGB);
        Graphics2D brush = strip.createGraphics();
        try {
            brush.setColor(Color.WHITE);
            brush.fillRect(0, 0, strip.getWidth(), strip.getHeight());
            brush.drawImage(copy, 0, padding, null);
        } finally {
            brush.dispose();
        }
        return strip;
    }

    int width() {
        return this.picture().getWidth();
    }

    int height() {
        return this.picture().getHeight();
    }
}
