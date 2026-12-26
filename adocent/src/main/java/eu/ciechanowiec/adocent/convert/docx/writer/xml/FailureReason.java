package eu.ciechanowiec.adocent.convert.docx.writer.xml;

import java.io.IOException;
import java.nio.file.FileSystemException;
import java.util.Optional;
import lombok.experimental.UtilityClass;

/**
 * Why reading or writing a file failed, as a sentence of the writer tells it.
 *
 * <p>A run reports the message of its failure alone, so the reason has to stand in that message. The
 * message of a failure of the file system repeats the path the sentence already names, so its reason
 * is told instead, and the kind of the failure where it gives no reason, such as a file that does not
 * exist or one that may not be opened. Any other failure is told by its message, or by its kind where
 * it has none.
 */
@UtilityClass
public final class FailureReason {

    /**
     * Tells why reading or writing a file failed.
     *
     * @param failure the failure
     * @return the reason, never empty
     */
    public static String of(IOException failure) {
        Optional<String> reason = failure instanceof FileSystemException system
            ? Optional.ofNullable(system.getReason()) : Optional.ofNullable(failure.getMessage());
        return reason.orElseGet(() -> failure.getClass().getSimpleName());
    }
}
