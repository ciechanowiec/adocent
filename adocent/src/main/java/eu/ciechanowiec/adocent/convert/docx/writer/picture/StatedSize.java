package eu.ciechanowiec.adocent.convert.docx.writer.picture;

import eu.ciechanowiec.adocent.picture.PictureLength;
import java.util.Optional;

/**
 * The width and the height a document states for a picture, each of which it may leave unstated.
 *
 * <p>A stated value that is no length the writer reads counts as unstated.
 *
 * @param width  the width, or nothing when the document states none
 * @param height the height, or nothing when the document states none
 */
public record StatedSize(Optional<PictureLength> width, Optional<PictureLength> height) {

    /**
     * Reads the width and the height a document states.
     *
     * @param width  the width, as stated, or nothing when the document states none
     * @param height the height, as stated, or nothing when the document states none
     * @return the stated size
     */
    public static StatedSize of(Optional<String> width, Optional<String> height) {
        return new StatedSize(width.flatMap(PictureLength::parsed), height.flatMap(PictureLength::parsed));
    }
}
