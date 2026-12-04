package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.host.ExternalAnswer;
import eu.ciechanowiec.adocent.host.ExternalCall;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.io.IOException;
import java.util.List;
import java.util.Optional;

/**
 * One call of an external tool the source rules read an answer out of.
 *
 * <p>One tool is called this way: the one that renders the pages of a page-described document as
 * pictures when the document carries no text layer. A call that returns anything but success is an absent
 * answer, because the rules that ask these questions all have something to report when the answer
 * does not arrive.
 *
 * <p>A tool that cannot be started at all is another matter, and it stops the run. An absent answer
 * says something about the archived file, while a missing or unusable tool says something about the
 * system the run is on, and a finding drawn from it would report a fault of that system as a fault of
 * the source. The runtime image carries both tools, so a run inside it never meets this, and a run
 * anywhere else that lacks one learns which instead of reading findings that are not about its
 * document.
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
     * @return what the call said, or nothing when it did not succeed or could not be waited out
     * @throws FailedRunException when the tool cannot be started
     */
    Optional<String> said() {
        Process started = this.started();
        try {
            return this.completed(started);
        } catch (IOException _) {
            return Optional.empty();
        }
    }

    private Process started() {
        try {
            return new ProcessBuilder(this.arguments()).redirectError(ProcessBuilder.Redirect.DISCARD).start();
        } catch (IOException exception) {
            throw new FailedRunException(
                "Reading an archived source needs the %s command, which could not be called"
                    .formatted(this.arguments().getFirst()),
                exception
            );
        }
    }

    /*
     * A thread asked to stop while the call is still running is left asked to stop, because the
     * answer that is no longer being waited for is nothing this reader may swallow the request for.
     */
    private Optional<String> completed(Process started) throws IOException {
        ExternalAnswer answer = new ExternalCall(started).answered();
        return answer.code() == SUCCESS ? Optional.of(answer.text()) : Optional.empty();
    }
}
