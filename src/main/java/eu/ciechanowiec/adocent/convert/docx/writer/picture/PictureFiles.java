package eu.ciechanowiec.adocent.convert.docx.writer.picture;

import eu.ciechanowiec.adocent.convert.docx.writer.xml.FailureReason;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.NotDirectoryException;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * The files of the pictures a document shows, read only from inside the project repository.
 *
 * <p>A picture is named relative to the directory of the document, and may climb out of that
 * directory as long as it stays inside the repository. A name that is absolute, carries a root or
 * starts with two slashes or backslashes, and a name that is an address, such as one of the web or of
 * a file, is refused before anything is read, since a conversion reads nothing outside the repository
 * and nothing over a network. The path the name resolves to passes the project path safety of the
 * repository, which refuses a path leaving the repository and a path through a symbolic link, and its
 * real path must still stand inside the real root of the repository. Only a regular file is read. A
 * path that passes all of this and leads to nothing, its directory missing among them, is no file to
 * read, which is no refusal. A path of which it cannot be told whether anything stands there, such as
 * one through a directory that may not be searched, is no missing picture, and stops the conversion
 * with the reason it cannot be told.
 *
 * @param repository the project repository the pictures are read from
 * @param directory  the directory the names of the pictures are resolved against
 */
public record PictureFiles(ProjectRepository repository, Path directory) {

    private static final Pattern ADDRESS = Pattern.compile("[A-Za-z][A-Za-z0-9+.-]*:.*", Pattern.DOTALL);

    /*
     * A name that starts with a slash or a backslash is absolute or carries a root, and a name that
     * opens with a scheme, a drive letter among them, is an address, on every system the writer runs on.
     */
    private static final Pattern ROOTED = Pattern.compile("[/\\\\].*", Pattern.DOTALL);

    /**
     * Reads the file of one picture.
     *
     * @param name the name the document points at the picture with
     * @return the bytes of the file, or nothing when nothing stands at its path
     * @throws FailedRunException when the name or the path it resolves to is refused, it cannot be told
     *                            whether anything stands at the path, or the file cannot be read
     */
    Optional<byte[]> read(String name) {
        Path file = this.repository().required(this.directory().resolve(this.relative(name))).value();
        return present(file) ? Optional.of(this.bytes(file)) : Optional.empty();
    }

    /*
     * Whether anything stands at the path. Only a path that leads to nothing is told apart from a
     * path whose existence cannot be told, which the file system answers alike when asked whether it
     * exists.
     */
    private static boolean present(Path file) {
        try {
            Files.readAttributes(file, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            return true;
        } catch (NoSuchFileException | NotDirectoryException _) {
            return false;
        } catch (IOException exception) {
            throw unreadable(file, exception);
        }
    }

    private byte[] bytes(Path file) {
        try {
            Path real = file.toRealPath();
            if (!real.startsWith(this.repository().root().toRealPath())) {
                throw new FailedRunException("The picture %s lies outside the project repository".formatted(file));
            }
            if (!Files.isRegularFile(real, LinkOption.NOFOLLOW_LINKS)) {
                throw new FailedRunException("The picture %s is no regular file".formatted(file));
            }
            return Files.readAllBytes(real);
        } catch (IOException exception) {
            throw unreadable(file, exception);
        }
    }

    private static FailedRunException unreadable(Path file, IOException exception) {
        return new FailedRunException(
            "The picture %s cannot be read: %s".formatted(file, FailureReason.of(exception)), exception
        );
    }

    private Path relative(String name) {
        if (ADDRESS.matcher(name).matches() || ROOTED.matcher(name).matches()) {
            throw refused(name);
        }
        return Path.of(name);
    }

    private static FailedRunException refused(String name) {
        return new FailedRunException(
            "The DOCX writer reads a picture only by a path relative to the document, which %s is not".formatted(name)
        );
    }
}
