package eu.ciechanowiec.adocent.convert.docx.writer.picture;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.picture.PictureSize;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.SequencedMap;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.function.IntSupplier;

/**
 * The pictures a document embeds, each once however often the document shows it.
 *
 * <p>A picture is known by the name the document points at it with, and is read from its file the
 * first time the document shows it, when its relationship is numbered. The pictures are carried,
 * related to and typed in the order of their names. The document is related to every picture, and
 * the notes to those they draw.
 */
public final class Pictures {

    private static final String WORD = "word/";

    private final PictureFiles files;

    private final TextWidth width;

    private final SortedMap<String, Medium> media;

    private final SortedMap<String, byte[]> contents;

    /**
     * Starts the pictures of one document, which embeds none yet.
     *
     * @param files the files the pictures are read from
     * @param width the width of the text no picture is drawn wider than
     */
    public Pictures(PictureFiles files, TextWidth width) {
        this.files = files;
        this.width = width;
        this.media = new TreeMap<>();
        this.contents = new TreeMap<>();
    }

    /**
     * Gives the width of the text no picture is drawn wider than.
     *
     * @return the width of the text
     */
    public TextWidth width() {
        return this.width;
    }

    /**
     * Embeds one picture, unless the document embeds it already.
     *
     * <p>A picture whose file does not exist is embedded nowhere and numbers nothing, and the document
     * shows its alternative text in its place.
     *
     * @param name      the name the document points at the picture with
     * @param numbering what numbers the relationship of a picture embedded for the first time
     * @return the embedded picture, or nothing when its file does not exist
     * @throws FailedRunException when the picture is refused, cannot be read or is no picture the writer
     *                            embeds
     */
    public Optional<Medium> embedded(String name, IntSupplier numbering) {
        return Optional.ofNullable(this.media.get(name)).or(
            () -> this.files.read(name).map(bytes -> this.first(name, bytes, numbering))
        );
    }

    private Medium first(String name, byte[] bytes, IntSupplier numbering) {
        PictureFormat format = PictureFormat.named(name);
        Medium medium = new Medium(numbering.getAsInt(), format, PictureSize.of(bytes, name));
        this.media.put(name, medium);
        this.contents.put(name, bytes);
        return medium;
    }

    /**
     * Gives the parts carrying the pictures, in the order of their names.
     *
     * @return the bytes of each part, under its name
     */
    public SequencedMap<String, byte[]> parts() {
        SequencedMap<String, byte[]> parts = new LinkedHashMap<>();
        this.media.forEach((name, medium) -> parts.put(WORD + medium.target(), this.bytes(name)));
        return parts;
    }

    /*
     * A picture is embedded together with its bytes, so every embedded picture has them.
     */
    private byte[] bytes(String name) {
        return Optional.ofNullable(this.contents.get(name)).orElseThrow().clone();
    }

    /**
     * Writes the relationships of the document to the pictures, in the order of their names.
     *
     * @return the markup of each relationship
     */
    public List<String> relationships() {
        return this.media.values().stream().map(Medium::relationship).toList();
    }

    /**
     * Writes the relationships of one part to the pictures it draws, in the order of their names.
     *
     * <p>A part other than the document, such as the part of the notes, reaches a picture only by a
     * relationship of its own.
     *
     * @param part the markup of the part
     * @return the markup of each relationship
     */
    public List<String> relationships(String part) {
        return this.media.values().stream().filter(medium -> medium.drawnIn(part)).map(Medium::relationship).toList();
    }
}
