package eu.ciechanowiec.adocent.rule.source;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.AffineTransformOp;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import javax.imageio.ImageIO;

/**
 * One archived picture, prepared for recognition and recognized.
 *
 * <p>The recognizer reads a coarse picture worse than a fine one, and a screenshot or a scan
 * archived as a source is often coarse. The picture is therefore recognized from a copy: the copy is drawn in
 * shades of gray on white, and it is enlarged by the smallest whole factor that makes it at least
 * two thousand pixels wide, up to threefold, so that a small picture is read at the size recognition
 * expects while a large one is left as it is.
 *
 * <p>A picture no copy can be drawn of, because its format is one the runtime cannot decode, is
 * recognized as it was archived. The recognizer decodes more formats than the runtime does, so a
 * picture that cannot be copied is not a picture that cannot be read.
 *
 * @param file the archived picture
 */
record PreparedPicture(Path file) {

    private static final int LEAST_WIDTH = 2000;

    private static final int LARGEST_FACTOR = 3;

    private static final String PREFIX = "adocent-recognition";

    private static final String SUFFIX = ".png";

    private static final String FORMAT = "png";

    /**
     * Recognizes the text of the picture.
     *
     * @return the recognized text, or nothing when none was recognized
     */
    Optional<String> recognized() {
        return this.decoded()
            .map(PreparedPicture::recognizedCopy)
            .orElseGet(() -> new Recognition(this.file()).said());
    }

    /*
     * A picture the runtime cannot decode is read as no picture at all, whether the decoder says so
     * by answering nothing or by failing over the bytes, because both leave the copy undrawn.
     */
    private Optional<BufferedImage> decoded() {
        try {
            return Optional.ofNullable(ImageIO.read(this.file().toFile()));
        } catch (IOException _) {
            return Optional.empty();
        }
    }

    private static Optional<String> recognizedCopy(BufferedImage picture) {
        try {
            Path written = Files.createTempFile(PREFIX, SUFFIX);
            return recognizedAt(written, picture);
        } catch (IOException _) {
            return Optional.empty();
        }
    }

    private static Optional<String> recognizedAt(Path written, BufferedImage picture) throws IOException {
        try {
            ImageIO.write(copied(picture), FORMAT, written.toFile());
            return new Recognition(written).said();
        } finally {
            discarded(written);
        }
    }

    /*
     * The copy is filled white before the picture is drawn, because a fresh gray canvas is black and
     * a picture with a transparent background would otherwise be drawn as black on black.
     */
    private static BufferedImage copied(BufferedImage picture) {
        int factor = Math.clamp(Math.ceilDiv(LEAST_WIDTH, picture.getWidth()), 1, LARGEST_FACTOR);
        BufferedImage copy = new BufferedImage(
            picture.getWidth() * factor, picture.getHeight() * factor, BufferedImage.TYPE_BYTE_GRAY
        );
        Graphics2D brush = copy.createGraphics();
        try {
            brush.setColor(Color.WHITE);
            brush.fillRect(0, 0, copy.getWidth(), copy.getHeight());
            AffineTransform enlargement = AffineTransform.getScaleInstance(factor, factor);
            brush.drawImage(picture, new AffineTransformOp(enlargement, AffineTransformOp.TYPE_BICUBIC), 0, 0);
        } finally {
            brush.dispose();
        }
        return copy;
    }

    /*
     * Takes the copy away once the call has ended. A copy that cannot be taken away lies outside the
     * project of the author and is nothing they read, so nothing is raised over it.
     */
    private static void discarded(Path written) {
        try {
            Files.deleteIfExists(written);
        } catch (IOException _) {
            // The copy is written outside the project of the author and is nothing they read.
        }
    }
}
