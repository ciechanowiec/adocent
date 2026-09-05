package eu.ciechanowiec.adocent.container;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * A Docker call the operating system has already started.
 *
 * <p>Three things are asked of a started call: what it produced, what it reported, and what it
 * returned. The first two are asked before the third, and at the same time as each other, because a
 * call whose streams are not drained can fill a pipe it writes to and never reach its own end.
 *
 * @param started the operating-system process behind the call
 */
public record DockerCall(Process started) {

    private static final String UNREADABLE = "Reading what Docker said failed";

    private static final String INTERRUPTED = "Waiting for the Docker call was interrupted";

    /**
     * Reads everything the call produced, to its end.
     *
     * @return what the call wrote to its standard output, read as UTF-8
     * @throws FailedRunException when what the call produced cannot be read
     */
    public String said() {
        return read(this.started().getInputStream());
    }

    /**
     * Reads everything the call reported, to its end.
     *
     * @return what the call wrote to its standard error, read as UTF-8
     * @throws FailedRunException when what the call reported cannot be read
     */
    public String reported() {
        return read(this.started().getErrorStream());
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

    private static String read(InputStream source) {
        try (InputStream reading = source) {
            return new String(reading.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new FailedRunException(UNREADABLE, exception);
        }
    }
}
