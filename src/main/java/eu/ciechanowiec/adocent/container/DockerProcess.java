package eu.ciechanowiec.adocent.container;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.FutureTask;

/**
 * One call of the Docker executable, made without a command shell.
 *
 * <p>A call is either captured or watched. A captured call is the container itself: its standard input
 * is the standard input of the person who ran adocent, what it produced and what it reported are read
 * rather than shown, and its exit code is returned unchanged. Reading rather than showing is what lets
 * the host draw the report of a run performed inside the image, since the container has no terminal to
 * decide anything about and no way to learn of one. A watched call is the preflight, whose text is the
 * only thing that tells one cause of an unusable Docker from another, and a call that cannot be
 * started at all is an answer rather than a failure.
 *
 * @param arguments the complete argument vector, the executable included
 */
public record DockerProcess(List<String> arguments) {

    private static final String UNSTARTABLE = "The Docker call could not be started";

    private static final String UNREPORTED = "Reading what Docker reported failed";

    private static final String INTERRUPTED = "Waiting for what Docker reported was interrupted";

    /**
     * Copies the argument vector so that the call adocent makes is the one it was given.
     */
    public DockerProcess {
        arguments = List.copyOf(arguments);
    }

    @Override
    public List<String> arguments() {
        return List.copyOf(this.arguments);
    }

    /**
     * Makes the call, reading what it produced and what it reported.
     *
     * @return what the call produced, reported, and returned
     * @throws FailedRunException when the Docker executable cannot be started, what the call said
     *                            cannot be read, or the wait is interrupted
     */
    public CapturedCall captured() {
        return read(
            this.attempted(
                new ProcessBuilder(this.arguments()).redirectInput(ProcessBuilder.Redirect.INHERIT)
            ).orElseThrow(() -> new FailedRunException(UNSTARTABLE))
        );
    }

    /**
     * Makes the call while reading what it says instead of showing it.
     *
     * @return what the call said and the exit code it returned, or an empty result when the Docker
     *         executable cannot be started at all
     * @throws FailedRunException when what the call said cannot be read or the wait is interrupted
     */
    public Optional<DockerReport> watched() {
        return this.attempted(new ProcessBuilder(this.arguments()).redirectErrorStream(true))
            .map(DockerProcess::reported);
    }

    /*
     * A virtual thread of its own drains one of the two streams while the caller drains the other.
     * Draining one after the other would stop at whichever pipe fills first, with the container
     * blocked on the stream nothing is reading yet and the host blocked on the stream nothing is
     * writing to.
     *
     * The call is ended however the reading of it turns out, as a watched call is, so a read that
     * fails leaves nothing running that the host has stopped waiting for.
     */
    private static CapturedCall read(DockerCall call) {
        FutureTask<String> diagnostics = new FutureTask<>(call::reported);
        try {
            Thread.startVirtualThread(diagnostics);
            String output = call.said();
            return new CapturedCall(call.ended(), output, reported(diagnostics));
        } finally {
            call.started().destroyForcibly();
            diagnostics.cancel(true);
        }
    }

    /**
     * Waits for what a call reported, read on a thread of its own.
     *
     * <p>A failure the reading stated about itself keeps its sentence, and anything else that stopped
     * it is a report that could not be read.
     *
     * @param diagnostics the reading of what the call reported
     * @return what the call reported
     * @throws FailedRunException when what the call reported cannot be read or the wait is interrupted
     */
    static String reported(Future<String> diagnostics) {
        try {
            return diagnostics.get();
        } catch (ExecutionException exception) {
            throw new FailedRunException(
                exception.getCause() instanceof FailedRunException failed
                    ? Optional.ofNullable(failed.getMessage()).orElse(UNREPORTED)
                    : UNREPORTED,
                exception
            );
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new FailedRunException(INTERRUPTED, exception);
        }
    }

    /*
     * A watched call is ended however the reading of it turns out. One read to its end has ended
     * already and this does nothing to it, and one whose output could not be read is a call nothing
     * is waiting for any more: a preflight that walked away from a running Docker would leave it
     * running for as long as adocent does.
     */
    private static DockerReport reported(DockerCall call) {
        try {
            String said = call.said();
            return new DockerReport(call.ended(), said);
        } finally {
            call.started().destroyForcibly();
        }
    }

    /*
     * The builder is taken as a parameter rather than built here because the two kinds of call differ
     * only in how their streams are arranged, and arranging them is the caller's decision.
     */
    private Optional<DockerCall> attempted(ProcessBuilder builder) {
        try {
            return Optional.of(new DockerCall(builder.start()));
        } catch (IOException _) {
            return Optional.empty();
        }
    }
}
