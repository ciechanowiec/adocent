package eu.ciechanowiec.adocent.convert.docx.writer.xml;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.AccessDeniedException;
import java.nio.file.FileSystemException;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;

/**
 * A failure of the file system is told by its reason rather than by the path its message repeats, and
 * by its kind where it gives no reason, as any other failure is where it gives no message.
 */
class FailureReasonTest {

    private static final String PATH = "/repository/picture.png";

    @Test
    void tellsAFailureOfTheFileSystemByItsReason() {
        assertEquals("Not a directory", FailureReason.of(new FileSystemException(PATH, null, "Not a directory")));
    }

    @Test
    void tellsAFailureOfTheFileSystemThatGivesNoReasonByItsKind() {
        assertEquals("AccessDeniedException", FailureReason.of(new AccessDeniedException(PATH)));
    }

    @Test
    @SneakyThrows
    void tellsAnyOtherFailureByItsMessageOrByItsKind() {
        assertEquals("Stream closed", FailureReason.of(new IOException("Stream closed")));
        try (DataInputStream empty = new DataInputStream(InputStream.nullInputStream())) {
            assertEquals("EOFException", FailureReason.of(assertThrows(EOFException.class, empty::readInt)));
        }
    }
}
