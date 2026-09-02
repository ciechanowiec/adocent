package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.host.ExternalCall;
import java.io.IOException;
import java.util.List;
import java.util.Optional;

/**
 * One call of an external tool the source rules read an answer out of.
 *
 * <p>Four tools are called this way: the one that extracts the text of a page-described document,
 * the one that renders its pages as pictures, the one that recognizes the text in a picture, and the
 * one that says what a version-control system pins. None of them is allowed to end the run. A tool that is not
 * installed, that cannot be started,
 * or that returns anything but success is an absent answer, because the rules that ask these
 * questions all have something to report when the answer does not arrive.
 *
 * <p>What the call writes to its error stream is dropped rather than read, so that a tool which
 * complains at length cannot fill the pipe it writes to and stop.
 *
 * <p>A call that outlives the patience of adocent is ended and read as one more absent answer, so a
 * tool that stops making progress over a file holds up neither the rest of the run nor the person
 * waiting on it.
 *
 * @param arguments the complete argument vector, the executable included
 */
record ToolRun(List<String> arguments) {

    private static final int SUCCESS = 0;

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
     *
     * The call is ended however the reading turns out. A call read to its end has ended already and
     * this does nothing to it, and a call whose output could not be read, or which was still running
     * when the wait ran out, is one nothing is waiting for any more.
     */
    private Optional<String> completed() throws IOException {
        ProcessBuilder builder = new ProcessBuilder(this.arguments())
            .redirectError(ProcessBuilder.Redirect.DISCARD);
        ExternalCall call = new ExternalCall(builder.start());
        try {
            String said = call.said();
            return call.ended().filter(code -> code == SUCCESS).map(_ -> said);
        } catch (InterruptedException _) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        } finally {
            call.discarded();
        }
    }
}
