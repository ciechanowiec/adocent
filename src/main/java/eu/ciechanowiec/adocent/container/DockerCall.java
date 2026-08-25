package eu.ciechanowiec.adocent.container;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * A Docker call the operating system has already started.
 *
 * <p>Two things are asked of a started call: what it said, and what it returned. They are asked in
 * that order, because a call whose output is not drained first can fill the pipe it writes to and
 * never reach its own end. Neither question is asked of a call adocent passes through, whose output
 * belongs to the person who ran adocent rather than to adocent.
 *
 * @param started the operating-system process behind the call
 */
public record DockerCall(Process started) {

    private static final String UNREADABLE = "Reading what Docker said failed";

    private static final String INTERRUPTED = "Waiting for the Docker call was interrupted";

    /**
     * Reads everything the call wrote, to its end.
     *
     * @return what the call said, read as UTF-8
     * @throws FailedRunException when what the call said cannot be read
     */
    public String said() {
        try (InputStream source = this.started().getInputStream()) {
            return new String(source.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new FailedRunException(UNREADABLE, exception);
        }
    }

    /**
     * Waits for the call to end.
     *
     * @return the exit code the call returned
     * @throws FailedRunException when the wait is interrupted
     */
    public int ended() {
        try {
            return this.started().waitFor();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new FailedRunException(INTERRUPTED, exception);
        }
    }
}
