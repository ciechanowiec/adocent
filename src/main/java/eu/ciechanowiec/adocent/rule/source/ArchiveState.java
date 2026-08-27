package eu.ciechanowiec.adocent.rule.source;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * One archived file as it stood when its text was read.
 *
 * <p>Reading the text of an archived source costs a call to an external tool or a walk through a
 * compressed container, and a document routinely quotes one source many times and is read by more
 * than one rule, so the text is remembered rather than read again. What it is remembered under has
 * to change whenever the file does, which is what the size and the moment of the last write say
 * without reading the bytes a second time.
 *
 * @param file    the place of the file
 * @param size    how many bytes the file held
 * @param changed the moment the file was last written, in milliseconds
 */
record ArchiveState(String file, long size, long changed) {

    private static final long UNREADABLE = -1;

    /**
     * Reads the state of a file.
     *
     * @param file the file to read the state of
     * @return the state, with the size and the moment left unread when the file cannot be asked
     */
    static ArchiveState of(Path file) {
        try {
            return new ArchiveState(
                file.toString(), Files.size(file), Files.getLastModifiedTime(file).toMillis()
            );
        } catch (IOException _) {
            return new ArchiveState(file.toString(), UNREADABLE, UNREADABLE);
        }
    }
}
