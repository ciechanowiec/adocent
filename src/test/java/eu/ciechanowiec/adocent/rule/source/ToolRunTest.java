package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/**
 * What a call of an external tool says when it answers, when it answers nothing, and when it cannot
 * be made at all.
 *
 * <p>None of these can be reached by running a rule over a document: the tools the source rules call
 * are installed wherever the build runs, and a rule that asks one of them nothing is a rule that
 * raises nothing. The call is therefore made from here, against a tool that is not installed, a call
 * that ends in failure, a call that succeeds, and a call the thread was already asked to stop during.
 */
class ToolRunTest {

    private static final String ABSENT = "adocent-tool-that-is-not-installed";

    private static final String SHELL = "sh";

    private static final String READ = "-c";

    /*
     * The call closes what it writes to and then stays alive, so that what it wrote is read to its
     * end while the call itself is still running and the wait is really waited.
     */
    private static final String SILENT = "exec 1>&-; sleep 2";

    @Test
    void stopsTheRunNamingAToolThatIsNotInstalled() {
        FailedRunException stopped = assertThrows(
            FailedRunException.class, () -> new ToolRun(List.of(ABSENT, "archived.pdf")).said()
        );
        assertEquals(
            "Reading an archived source needs the %s command, which could not be called".formatted(ABSENT),
            stopped.getMessage()
        );
    }

    /*
     * The boundary between the two kinds of failure: the call starts and speaks, and only its exit
     * code says it failed. That is an answer about the file it was given, so it is no answer rather
     * than the end of the run.
     */
    @Test
    void readsNoAnswerOutOfACallThatStartedAndFailed() {
        assertTrue(new ToolRun(List.of(SHELL, READ, "echo partial; exit 1")).said().isEmpty());
    }

    @Test
    void readsWhatASucceedingCallWrote() {
        assertEquals(Optional.of("extracted\n"), new ToolRun(List.of(SHELL, READ, "echo extracted")).said());
    }

    @Test
    void readsNoAnswerOutOfACallTheThreadWasAskedToStopDuring() {
        Thread.currentThread().interrupt();
        try {
            Optional<String> said = new ToolRun(List.of(SHELL, READ, SILENT)).said();
            assertTrue(said.isEmpty());
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            assertTrue(Thread.interrupted());
        }
    }

    @Test
    void carriesTheArgumentVectorItWasGiven() {
        List<String> arguments = List.of(SHELL, READ, SILENT);
        assertFalse(new ToolRun(arguments).arguments().isEmpty());
    }
}
