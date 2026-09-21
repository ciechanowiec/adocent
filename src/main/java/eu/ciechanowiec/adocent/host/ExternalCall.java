package eu.ciechanowiec.adocent.host;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;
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
 * <p>A call is the caller's to end. Ending one that already ended does nothing at all, and ending one
 * that has not is the whole point, so a caller ends every call it starts once it is done with it,
 * whichever way it is done: what is not ended goes on running for as long as adocent does.
 *
 * @param started  the operating-system process behind the call
 * @param patience how long the call is waited for before it is read as having answered nothing
 */
public record ExternalCall(Process started, Duration patience) {

    /*
     * Long enough that no tool doing its work is cut off: the slowest thing asked of one here is
     * recognizing the text of a scanned page, which is measured in seconds. What is cut off at this
     * length is a call that stopped making progress rather than a call still making it.
     */
    private static final Duration PATIENCE = Duration.ofMinutes(5);

    /**
     * Takes on a started call, waited for as long as adocent waits for a tool of its own.
     *
     * @param started the operating-system process behind the call
     */
    public ExternalCall(Process started) {
        this(started, PATIENCE);
    }

    /**
     * Reads everything the call wrote, to its end.
     *
     * @return what the call said, read as UTF-8
     * @throws IOException when what the call said cannot be read
     */
    public String said() throws IOException {
        return new String(this.bytes(), StandardCharsets.UTF_8);
    }

    /**
     * Reads raw output and waits for the process within one bounded wait.
     *
     * @return the bytes the completed call wrote, without decoding binary content
     * @throws IOException when the output cannot be read, the call times out or the thread is
     *                     interrupted. Interruption remains set on the calling thread
     */
    public byte[] bytes() throws IOException {
        long began = System.nanoTime();
        FutureTask<byte[]> reading = new FutureTask<>(this::read);
        Thread.startVirtualThread(reading);
        try {
            byte[] output = reading.get(this.remaining(began).toNanos(), TimeUnit.NANOSECONDS);
            this.awaitExit(began);
            return output;
        } catch (TimeoutException exception) {
            throw new IOException("The external tool timed out after %s".formatted(this.patience()), exception);
        } catch (ExecutionException exception) {
            throw new IOException("The external tool output cannot be read", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IOException("The external tool output reading was interrupted", exception);
        } finally {
            this.discarded();
            reading.cancel(true);
        }
    }

    private byte[] read() throws IOException {
        try (InputStream stream = this.started().getInputStream()) {
            return stream.readAllBytes();
        }
    }

    private void awaitExit(long began) throws IOException, InterruptedException {
        if (!this.started().waitFor(this.remaining(began))) {
            throw new IOException("The external tool timed out after %s".formatted(this.patience()));
        }
    }

    private Duration remaining(long began) {
        return Duration.ofNanos(Math.max(0L, this.patience().toNanos() - (System.nanoTime() - began)));
    }

    /**
     * Waits for the call as long as adocent waits for one.
     *
     * @return the exit code the call returned, or nothing when the wait ran out first
     * @throws InterruptedException when the thread doing the waiting is asked to stop
     */
    public Optional<Integer> ended() throws InterruptedException {
        return this.started().waitFor(this.patience())
            ? Optional.of(this.started().exitValue())
            : Optional.empty();
    }

    /**
     * Ends the call, which does nothing to one that has already ended.
     */
    public void discarded() {
        this.started().destroyForcibly();
    }
}
