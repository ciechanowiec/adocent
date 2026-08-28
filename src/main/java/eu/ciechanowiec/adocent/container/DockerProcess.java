package eu.ciechanowiec.adocent.container;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.io.IOException;
import java.util.List;
import java.util.Optional;

/**
 * One call of the Docker executable, made without a command shell.
 *
 * <p>A call is either passed through or watched. A passed-through call is the container itself: its
 * standard input, standard output, and standard error are the streams of the person who ran adocent,
 * and its exit code is returned unchanged. A watched call is the preflight: adocent reads what it
 * said instead of showing it, because that text is the only thing that tells one cause of an unusable
 * Docker from another, and a call that cannot be started at all is an answer rather than a failure.
 *
 * @param arguments the complete argument vector, the executable included
 */
public record DockerProcess(List<String> arguments) {

    private static final String UNSTARTABLE = "The Docker call could not be started";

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
     * Makes the call on the streams of the person who ran adocent.
     *
     * @return the exit code the call returned, unchanged
     * @throws FailedRunException when the Docker executable cannot be started or the wait is
     *                            interrupted
     */
    public int passedThrough() {
        return this.attempted(new ProcessBuilder(this.arguments()).inheritIO())
            .orElseThrow(() -> new FailedRunException(UNSTARTABLE))
            .ended();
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
