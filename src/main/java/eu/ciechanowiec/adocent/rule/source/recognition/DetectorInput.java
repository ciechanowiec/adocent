package eu.ciechanowiec.adocent.rule.source.recognition;

import eu.ciechanowiec.adocent.model.Tensor;
import java.awt.image.BufferedImage;

/**
 * One normalized picture as the line detector reads it.
 *
 * <p>The detector reads a picture whose sides are multiples of thirty-two pixels and whose shorter
 * side is long enough for a line to be found, so the normalized size is rounded to the nearest such
 * size and the picture is resampled to it in one step from its own size, and its colours are folded
 * into the block of numbers the model was trained on: blue, green, and red planes in turn, each
 * value scaled to one and centred on zero. The block remembers by how much the normalized copy was
 * resampled, so that a line found in the block is placed back on that copy.
 *
 * @param picture the normalized picture
 */
record DetectorInput(NormalizedPicture picture) {

    private static final int MULTIPLE = 32;

    private static final int LEAST_SIDE = 736;

    private static final int CHANNELS = 3;

    private static final int BATCH = 1;

    private static final float SCALE = 1 / 255.0F;

    private static final float MEAN = 0.5F;

    private static final float DEVIATION = 0.5F;

    /**
     * Folds the picture into the block the detector reads.
     *
     * @return the block, one picture of three planes
     */
    Tensor tensor() {
        int width = this.fed(this.picture().width());
        int height = this.fed(this.picture().height());
        BufferedImage resampled = NormalizedPicture.resampled(this.picture().source(), width, height);
        float[] values = new float[CHANNELS * height * width];
        for (int at = 0; at < height * width; at += 1) {
            Pixel pixel = Pixel.of(resampled.getRGB(at % width, at / width));
            values[at] = normalized(pixel.blue());
            values[height * width + at] = normalized(pixel.green());
            values[(CHANNELS - 1) * height * width + at] = normalized(pixel.red());
        }
        return new Tensor(values, BATCH, CHANNELS, height, width);
    }

    /**
     * Reads by how much a coordinate of the detector's answer is stretched to reach the picture.
     *
     * @return the width of the picture over the width the detector read
     */
    double stretchAcross() {
        return (double) this.picture().width() / this.fed(this.picture().width());
    }

    /**
     * Reads by how much a coordinate of the detector's answer is stretched to reach the picture.
     *
     * @return the height of the picture over the height the detector read
     */
    double stretchDown() {
        return (double) this.picture().height() / this.fed(this.picture().height());
    }

    /*
     * The side the detector is fed: enlarged when the shorter side of the picture is too short for a
     * line to be found, and rounded to the nearest multiple the model reads, halves going to the
     * even multiple the way the models were proven.
     */
    private int fed(int side) {
        int shorter = Math.min(this.picture().width(), this.picture().height());
        double factor = shorter < LEAST_SIDE ? (double) LEAST_SIDE / shorter : 1;
        return Math.max(MULTIPLE, (int) Math.rint(side * factor / MULTIPLE) * MULTIPLE);
    }

    private static float normalized(int channel) {
        return (channel * SCALE - MEAN) / DEVIATION;
    }
}
