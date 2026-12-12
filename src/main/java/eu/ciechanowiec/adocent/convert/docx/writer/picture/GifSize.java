package eu.ciechanowiec.adocent.convert.docx.writer.picture;

import java.nio.ByteOrder;
import lombok.experimental.UtilityClass;

/**
 * The size of a GIF picture: the size of its logical screen, at the density of a picture that states
 * none, since the format states no density.
 */
@UtilityClass
final class GifSize {

    private static final int WIDTH = 6;

    private static final int HEIGHT = 8;

    /**
     * Reads the size of a GIF picture.
     *
     * @param bytes the bytes of the picture
     * @return the size
     */
    static PictureSize of(PictureBytes bytes) {
        PictureBytes read = bytes.ordered(ByteOrder.LITTLE_ENDIAN);
        return new PictureSize(read.pair(WIDTH), read.pair(HEIGHT), Density.UNSTATED);
    }
}
