package eu.ciechanowiec.adocent.rule.source.recognition;

import eu.ciechanowiec.adocent.model.Tensor;
import java.awt.image.BufferedImage;

/**
 * One line of text as the reader reads it.
 *
 * <p>The reader reads a line forty-eight pixels high, as wide as keeps the letters in proportion,
 * and never narrower than the width of a short line, the rest being left blank on the right. The
 * colours are folded the way the detector's are: blue, green, and red planes in turn, scaled to one
 * and centred on zero.
 *
 * @param line the line, left to right
 */
record ReaderInput(BufferedImage line) {

    private static final int HEIGHT = 48;

    private static final int LEAST_WIDTH = 320;

    private static final int CHANNELS = 3;

    private static final int BATCH = 1;

    private static final float SCALE = 1 / 255.0F;

    private static final float MEAN = 0.5F;

    private static final float DEVIATION = 0.5F;

    /**
     * Folds the line into the block the reader reads.
     *
     * @return the block, one line of three planes
     */
    Tensor tensor() {
        double ratio = this.line().getWidth() / (double) this.line().getHeight();
        int width = (int) Math.floor(HEIGHT * Math.max((double) LEAST_WIDTH / HEIGHT, ratio));
        int drawn = Math.min((int) Math.ceil(HEIGHT * ratio), width);
        BufferedImage resampled = NormalizedPicture.resampled(this.line(), drawn, HEIGHT);
        float[] values = new float[CHANNELS * HEIGHT * width];
        for (int drawnAt = 0; drawnAt < HEIGHT * drawn; drawnAt += 1) {
            Pixel pixel = Pixel.of(resampled.getRGB(drawnAt % drawn, drawnAt / drawn));
            int at = drawnAt / drawn * width + drawnAt % drawn;
            values[at] = normalized(pixel.blue());
            values[HEIGHT * width + at] = normalized(pixel.green());
            values[(CHANNELS - 1) * HEIGHT * width + at] = normalized(pixel.red());
        }
        return new Tensor(values, BATCH, CHANNELS, HEIGHT, width);
    }

    private static float normalized(int channel) {
        return (channel * SCALE - MEAN) / DEVIATION;
    }
}
