package eu.ciechanowiec.adocent.host;

import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * A file read as UTF-8 text, whose failure to read is named by what went wrong.
 *
 * <p>A missing file, a file the account may not open and a file holding bytes that are not UTF-8
 * each ask the author for a different fix, so each is told as itself rather than all of them as a
 * file that cannot be read.
 *
 * @param kind what the file is to the run, such as {@code file} or {@code vocabulary file}
 * @param path the file to read
 */
public record TextFile(String kind, Path path) {

    private static final List<Map.Entry<Class<? extends IOException>, String>> REASONS = List.of(
        Map.entry(NoSuchFileException.class, " does not exist"),
        Map.entry(AccessDeniedException.class, " cannot be opened, because reading it is not permitted"),
        Map.entry(CharacterCodingException.class, " is not UTF-8 text. Save it with UTF-8 encoding")
    );

    /**
     * Reads every line of the file.
     *
     * @return the lines, in the order they were written
     * @throws FailedRunException when the file cannot be read as UTF-8 text
     */
    public List<String> lines() {
        try {
            return Files.readAllLines(this.path());
        } catch (IOException exception) {
            throw this.failed(exception);
        }
    }

    /**
     * Reads the whole file.
     *
     * @return the text of the file
     * @throws FailedRunException when the file cannot be read as UTF-8 text
     */
    public String text() {
        try {
            return Files.readString(this.path());
        } catch (IOException exception) {
            throw this.failed(exception);
        }
    }

    /*
     * The cause is told apart by its type rather than read out of its message, because the message of
     * a file system failure is written for the platform rather than for the author.
     */
    private FailedRunException failed(IOException exception) {
        String named = "The %s %s".formatted(this.kind(), ShownPath.here().of(this.path()));
        return new FailedRunException(named + reason(exception), exception);
    }

    private static String reason(IOException exception) {
        return REASONS.stream()
            .filter(known -> known.getKey().isInstance(exception))
            .map(Map.Entry::getValue)
            .findFirst()
            .orElseGet(
                () -> " cannot be read: " + Objects.requireNonNullElse(
                    exception.getMessage(), exception.getClass().getSimpleName()
                )
            );
    }
}
