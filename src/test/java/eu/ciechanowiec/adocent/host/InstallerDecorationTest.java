package eu.ciechanowiec.adocent.host;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.Map;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/*
 * When the installer decorates what it writes, which it decides the way every adocent command decides it.
 *
 * A test reaches no terminal, so a run is plain unless its environment demands decoration, which
 * CLICOLOR_FORCE does. That makes both faces of the installer reachable from here: the plain one a
 * pipe or a log receives, and the decorated one a reader's terminal receives, spinner frames included.
 */
class InstallerDecorationTest {

    private static final String ESCAPE = "\u001b";

    private static final String ERASED = "\r\u001b[2K";

    private static final String CURSOR_HIDDEN = "\u001b[?25l";

    private static final String CURSOR_SHOWN = "\u001b[?25h";

    @Test
    void writesNeitherEscapesNorMarksOnStreamsThatReachNoTerminal(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerScene.released(root);
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertTrue(outcome.completed(), outcome.diagnostics());
        InstallerScene.assertPlain(outcome.output());
        InstallerScene.assertPlain(outcome.diagnostics());
    }

    @Test
    void marksEveryCompletedStepWhenTheEnvironmentDemandsDecoration(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerScene.released(root, InstallerScene.FORCED);
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertTrue(outcome.completed(), outcome.diagnostics());
        assertTrue(outcome.output().contains(ESCAPE), outcome.output());
        assertTrue(outcome.output().contains("✔ "), outcome.output());
    }

    /*
     * A spinner hides the cursor while it draws and erases its line when it stops, so every step it
     * animated leaves no frame behind and the reader's cursor comes back as often as it went away.
     */
    @Test
    void erasesEverySpinnerAndGivesTheCursorBack(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerScene.released(root, InstallerScene.FORCED);
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertTrue(outcome.completed(), outcome.diagnostics());
        long hidden = occurrences(outcome.output(), CURSOR_HIDDEN);
        assertEquals(2, hidden, outcome.output());
        assertEquals(hidden, occurrences(outcome.output(), CURSOR_SHOWN), outcome.output());
        assertTrue(outcome.output().contains(ERASED + CURSOR_SHOWN), outcome.output());
    }

    @Test
    void refusesWithoutDecorationWhenNoColorIsSetHoweverDecorationIsDemanded(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerScene.released(root, Map.of("NO_COLOR", "1", "CLICOLOR_FORCE", "1"));
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertTrue(outcome.completed(), outcome.diagnostics());
        InstallerScene.assertPlain(outcome.output());
    }

    /*
     * The convention behind NO_COLOR says an empty value states nothing, so the demand beside it is
     * what decides.
     */
    @Test
    void readsAnEmptyNoColorAsStatingNothing(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerScene.released(root, Map.of("NO_COLOR", "", "CLICOLOR_FORCE", "1"));
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertTrue(outcome.completed(), outcome.diagnostics());
        assertTrue(outcome.output().contains(ESCAPE), outcome.output());
    }

    /*
     * A demand outranks the refusals read after it, which is the order Terminal reads them in.
     */
    @Test
    void decoratesADumbTerminalWhenDecorationIsDemanded(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerScene.released(
            root, Map.of("TERM", "dumb", "CLICOLOR", "0", "CLICOLOR_FORCE", "1")
        );
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertTrue(outcome.completed(), outcome.diagnostics());
        assertTrue(outcome.output().contains(ESCAPE), outcome.output());
    }

    @Test
    void readsADemandOfZeroAsNoDemand(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerScene.released(root, Map.of("CLICOLOR_FORCE", "0"));
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertTrue(outcome.completed(), outcome.diagnostics());
        InstallerScene.assertPlain(outcome.output());
    }

    @Test
    void marksARefusalOnTheDiagnosticStream(@TempDir Path root) {
        InstallerSandbox sandbox = InstallerSandbox.in(root, InstallerScene.SHELL, InstallerScene.FORCED);
        RecordingProgram.curl(sandbox.tools(), InstallerScene.RELEASE_JAR);
        InstallerOutcome outcome = sandbox.install(sandbox.elsewhere());
        assertEquals(1, outcome.code());
        assertTrue(outcome.diagnostics().contains("✖ "), outcome.diagnostics());
        assertTrue(outcome.diagnostics().contains("adocent needs Java 25, and no java is on PATH"));
    }

    private static long occurrences(String text, String sought) {
        return Pattern.compile(Pattern.quote(sought)).matcher(text).results().count();
    }
}
