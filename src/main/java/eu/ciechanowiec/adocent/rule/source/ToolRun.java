package eu.ciechanowiec.adocent.rule.source;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

/**
 * One call of an external tool the source rules read an answer out of.
 *
 * <p>Three tools are called this way: the one that extracts the text of a page-described document,
 * the one that recognizes the text in a picture, and the one that says what a version-control system
 * pins. None of them is allowed to end the run. A tool that is not installed, that cannot be started,
 * or that returns anything but success is an absent answer, because the rules that ask these
 * questions all have something to report when the answer does not arrive.
 *
 * <p>What the call writes to its error stream is dropped rather than read, so that a tool which
 * complains at length cannot fill the pipe it writes to and stop.
 *
 * @param arguments the complete argument vector, the executable included
 */
record ToolRun(List<String> arguments) {

    /**
     * Copies the argument vector so that the call adocent makes is the one it was given.
     */
    ToolRun {
        arguments = List.copyOf(arguments);
    }

    @Override
    public List<String> arguments() {
        return List.copyOf(this.arguments);
    }

    /**
     * Makes the call and reads what it wrote.
     *
     * @return what the call said, or nothing when it could not be made or did not succeed
     */
    Optional<String> said() {
        try {
            return this.completed();
        } catch (IOException _) {
            return Optional.empty();
        }
    }

    /*
     * A thread asked to stop while the call is still running is left asked to stop, because the
     * answer that is no longer being waited for is nothing this reader may swallow the request for.
     */
    private Optional<String> completed() throws IOException {
        ProcessBuilder builder = new ProcessBuilder(this.arguments())
            .redirectError(ProcessBuilder.Redirect.DISCARD);
        try {
            Process started = builder.start();
            String said = read(started);
            return started.waitFor() == 0 ? Optional.of(said) : Optional.empty();
        } catch (InterruptedException _) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        }
    }

    /*
     * What the call wrote is drained before the wait, because a call whose output nobody reads can
     * fill the pipe it writes to and never reach its own end.
     */
    private static String read(Process started) throws IOException {
        try (InputStream stream = started.getInputStream()) {
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
