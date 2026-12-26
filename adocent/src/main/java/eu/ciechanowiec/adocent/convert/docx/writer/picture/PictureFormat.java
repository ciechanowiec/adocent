package eu.ciechanowiec.adocent.convert.docx.writer.picture;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.Arrays;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * The kind of picture a file is, as its name tells it.
 *
 * <p>The kind decides the extension of the part that carries a picture, which the picture is typed
 * by, whatever the bytes of the file hold. A vector picture is drawn by the word processor
 * itself, with no raster picture beside it.
 */
public enum PictureFormat {

    /**
     * A PNG picture.
     */
    PNG("png", "png"),

    /**
     * A JPEG picture.
     */
    JPEG("jpg", "jpg|jpeg"),

    /**
     * A GIF picture.
     */
    GIF("gif", "gif"),

    /**
     * An SVG picture.
     */
    SVG("svg", "svg");

    private final String extension;

    private final Pattern names;

    /*
     * The names are the extensions a name of the kind may end in, as alternatives of one pattern, so
     * that the kind holds nothing that could change.
     */
    PictureFormat(String extension, String names) {
        this.extension = extension;
        this.names = Pattern.compile(names);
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
        return Arrays.stream(values()).filter(format -> format.names.matcher(extension).matches()).findFirst()
            .orElseThrow(
                () -> new FailedRunException(
                    "The DOCX writer cannot embed the picture %s, which is no PNG, JPEG, GIF or SVG file".formatted(
                        name
                    )
                )
            );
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
    public boolean vector() {
        return this == SVG;
    }
}
