package eu.ciechanowiec.adocent.rule.source.recognition;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Optional;
import javax.imageio.ImageIO;

/**
 * One archived picture, decoded and read by the recognition models.
 *
 * <p>The runtime decodes every picture format the extraction table names, the WEBP format through
 * the plugin the JAR carries beside the others. A picture the runtime cannot decode,
 * whether the decoder answers nothing or fails over the bytes, is a picture no text is read in, and
 * the quote check reports it as one to be verified by eye.
 *
 * @param file the archived picture
 */
public record PreparedPicture(Path file) {

    /**
     * Reads the text of the picture.
     *
     * @return the text, or nothing when the picture could not be decoded or no text was read
     */
    public Optional<RecognizedText> recognized() {
        return this.decoded().flatMap(picture -> new Recognition(picture).said());
    }

    private Optional<BufferedImage> decoded() {
        try {
            return Optional.ofNullable(ImageIO.read(this.file().toFile()));
        } catch (IOException _) {
            return Optional.empty();
        }
    }
}
