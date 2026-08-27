package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/**
 * What a call of an external tool says when the call cannot be made or cannot be waited out.
 *
 * <p>Both are answers rather than failures, and neither can be reached by running a rule over a
 * document: the tools the source rules call are installed wherever the build runs, and a rule that
 * asks one of them nothing is a rule that raises nothing. The call is therefore made from here, once
 * against a tool that is not installed and once with the thread already asked to stop.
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
    void readsNoAnswerOutOfAToolThatIsNotInstalled() {
        assertTrue(new ToolRun(List.of(ABSENT)).said().isEmpty());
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
