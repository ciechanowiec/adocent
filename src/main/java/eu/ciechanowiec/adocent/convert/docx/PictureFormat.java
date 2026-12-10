package eu.ciechanowiec.adocent.convert.docx;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * The kind of picture a file is, as its name tells it.
 *
 * <p>The kind decides the content type a picture is carried under and the extension of the part that
 * carries it, whatever the bytes of the file hold. A vector picture is drawn by the word processor
 * itself, with no raster picture beside it.
 */
enum PictureFormat {

    /**
     * A PNG picture.
     */
    PNG("image/png", "png", List.of("png")),

    /**
     * A JPEG picture.
     */
    JPEG("image/jpeg", "jpg", List.of("jpg", "jpeg")),

    /**
     * A GIF picture.
     */
    GIF("image/gif", "gif", List.of("gif")),

    /**
     * An SVG picture.
     */
    SVG("image/svg+xml", "svg", List.of("svg"));

    private final String type;

    private final String extension;

    private final List<String> names;

    PictureFormat(String type, String extension, List<String> names) {
        this.type = type;
        this.extension = extension;
        this.names = names;
    }

    /**
     * Tells the kind of a picture by the extension of its name, whatever its case.
     *
     * @param name the name of the picture, as the document points at it
     * @return the kind of the picture
     * @throws FailedRunException when the name tells no kind the writer embeds
     */
    static PictureFormat named(String name) {
        String extension = name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        return Arrays.stream(values()).filter(format -> format.names.contains(extension)).findFirst().orElseThrow(
            () -> new FailedRunException(
                "The DOCX writer cannot embed the picture %s, which is no PNG, JPEG, GIF or SVG file".formatted(name)
            )
        );
    }

    /**
     * Gives the content type a picture of the kind is carried under.
     *
     * @return the content type
     */
    String type() {
        return this.type;
    }

    /**
     * Gives the extension of the part a picture of the kind is carried in.
     *
     * @return the extension, without its dot
     */
    String extension() {
        return this.extension;
    }

    /**
     * Tells whether a picture of the kind is a vector picture.
     *
     * @return whether it is an SVG picture
     */
    boolean vector() {
        return this == SVG;
    }
}
