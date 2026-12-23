package eu.ciechanowiec.adocent.convert.pdf;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * The pictures one PDF conversion could not draw, as the Ruby styling names them.
 *
 * <p>The PDF converter puts the alternative text of a picture in the place of one it cannot draw and says
 * so only in a log nobody reads, so a reader would be handed a document with pictures missing and the
 * author would never learn of it. The styling names each such picture here instead, and the conversion is
 * refused once the converter has ended. It is not stopped from within, because the converter catches what
 * is raised while it draws a picture.
 */
final class UndrawnPictures implements Consumer<String> {

    private static final String REFUSAL = "The PDF export cannot draw %s, because %s";

    private final Path root;

    private final AtomicReference<Optional<String>> first;

    /**
     * Prepares to be told of the pictures one conversion cannot draw.
     *
     * @param root the root of the project repository, which the pictures are named from
     */
    UndrawnPictures(Path root) {
        this.root = root;
        this.first = new AtomicReference<>(Optional.empty());
    }

    /**
     * Notes one picture that could not be drawn.
     *
     * @param picture the path of the picture, or nothing at all for one written into the document itself
     */
    @Override
    public void accept(String picture) {
        this.first.compareAndSet(Optional.empty(), Optional.of(picture));
    }

    /**
     * Stops the run when a picture could not be drawn.
     *
     * @throws FailedRunException naming the first picture that could not be drawn
     */
    void refused() {
        Objects.requireNonNull(this.first.get()).ifPresent(
            picture -> {
                throw new FailedRunException(this.refusal(picture));
            }
        );
    }

    private String refusal(String picture) {
        if (picture.isEmpty()) {
            return REFUSAL.formatted("an image written into the document", unreadable());
        }
        Path file = this.root.resolve(picture);
        Path shown = file.startsWith(this.root) ? this.root.relativize(file) : file;
        return REFUSAL.formatted(
            "the image %s".formatted(shown),
            Files.isReadable(file) ? unreadable() : "the file is missing or cannot be read"
        );
    }

    private static String unreadable() {
        return "it is damaged or in a format other than PNG, JPEG, or SVG";
    }
}
