package eu.ciechanowiec.adocent.host;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * One call of an external tool the operating system has already started.
 *
 * <p>Two things are asked of a started call: what it said, and how it ended. They are asked in that
 * order, because a call whose output is not drained first can fill the pipe it writes to and never
 * reach its own end.
 *
 * <p>Neither question is waited on without end. A tool handed a document it cannot make progress
 * over stops answering rather than refusing, and a run that waited on it would hold every remaining
 * document behind one file, on a terminal showing nothing, for as long as anybody left it there. The
 * wait therefore runs out, and a call that outlives it is ended with an output-read failure. Each
 * caller keeps its own policy for an unavailable answer.
 *
 * <p>The call is ended once it is answered, whichever way the answer turns out, so nothing a caller
 * starts goes on running for as long as adocent does. Ending one that already ended does nothing.
 *
 * @param started  the operating-system process behind the call
 * @param patience how long the call is waited for before it is read as having answered nothing
 */
public record ExternalCall(Process started, Duration patience) {

    /**
     * How long adocent waits for a tool of its own.
     *
     * <p>Long enough that no tool doing its work is cut off: the slowest thing asked of one here is
     * recognizing the text of a scanned page, which is measured in seconds. What is cut off at this
     * length is a call that stopped making progress rather than a call still making it.
     */
    public static final Duration PATIENCE = Duration.ofMinutes(5);

    /**
     * Takes on a started call, waited for as long as adocent waits for a tool of its own.
     *
     * @param started the operating-system process behind the call
     */
    public ExternalCall(Process started) {
        this(started, PATIENCE);
    }

    /**
     * Reads everything the call wrote and waits for it to end, within one bounded wait.
     *
     * @return what the completed call wrote and the exit code it returned
     * @throws IOException when the output cannot be read, the call times out or the thread is
     *                     interrupted. Interruption remains set on the calling thread
     */
    public ExternalAnswer answered() throws IOException {
        long began = System.nanoTime();
        FutureTask<byte[]> reading = new FutureTask<>(this::read);
        Thread.startVirtualThread(reading);
        try {
            byte[] output = reading.get(this.remaining(began).toNanos(), TimeUnit.NANOSECONDS);
            return new ExternalAnswer(this.exited(began), ByteBuffer.wrap(output));
        } catch (TimeoutException exception) {
            throw new IOException("The external tool timed out after %s".formatted(this.patience()), exception);
        } catch (ExecutionException exception) {
            throw new IOException("The external tool output cannot be read", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IOException("The external tool output reading was interrupted", exception);
        } finally {
            this.started().destroyForcibly();
            reading.cancel(true);
        }
    }

    private byte[] read() throws IOException {
        try (InputStream stream = this.started().getInputStream()) {
            return stream.readAllBytes();
        }
    }

    private int exited(long began) throws IOException, InterruptedException {
        if (!this.started().waitFor(this.remaining(began))) {
            throw new IOException("The external tool timed out after %s".formatted(this.patience()));
        }
        return this.started().exitValue();
    }

    private Duration remaining(long began) {
        return Duration.ofNanos(Math.max(0L, this.patience().toNanos() - (System.nanoTime() - began)));
    }
}
