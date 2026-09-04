package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/*
 * The completion script the command writes. What is read for throughout is that the script states
 * the grammar rather than a copy of it, so every name asked about here is asked about because the
 * grammar declares it, and a grammar edited without the script following would be caught.
 */
class CompletionCommandTest {

    private static final String MARKER = "$(IFS=\" \"; compgen -W \"${flag_opts} ${arg_opts}\"";

    private static final String ANCHOR = "${IFS}";

    private static final String COMMAND = "completion";

    @ParameterizedTest
    @ValueSource(strings = {"init", "lint", "convert", "rules", "rule", "completion"})
    void namesEveryPublicCommandInTheScript(String command) {
        assertTrue(CompletionRequest.script().contains(command), command);
    }

    @ParameterizedTest
    @ValueSource(strings = {"'-h'", "'--help'", "'-V'", "'--version'", "'-t'", "'--to'"})
    void namesEveryOptionTheGrammarDeclaresInTheScript(String option) {
        assertTrue(CompletionRequest.script().contains(option), option);
    }

    @Test
    void namesTheSubcommandsOfRuleAuthoringInTheScript() {
        String script = CompletionRequest.script();
        assertTrue(script.contains("api create"), script);
    }

    /*
     * The generated script offers option names only where the word being completed already starts
     * with a dash. Every branch that answers an empty word is made to offer them as well, so a
     * reader pressing the completion key on a command carrying nothing but options is answered
     * rather than left with the fallback of the shell.
     */
    @Test
    void offersTheOptionsOfACommandOnAnEmptyWordToo() {
        List<String> lines = CompletionRequest.script().lines().toList();
        long anchors = lines.stream().filter(line -> line.contains(ANCHOR)).count();
        long offers = lines.stream().filter(line -> line.contains(MARKER)).count();
        assertEquals(anchors, offers);
        assertTrue(anchors > 0, CompletionRequest.script());
    }

    @Test
    void writesTheOptionOfferBesideEveryBranchItBelongsTo() {
        List<String> lines = CompletionRequest.script().lines().toList();
        for (int index = 0; index < lines.size() - 1; index += 1) {
            if (lines.get(index).contains(ANCHOR)) {
                assertTrue(lines.get(index + 1).contains(MARKER), lines.get(index));
            }
        }
        assertFalse(lines.isEmpty());
    }

    /*
     * The installer runs this command and a reader has no occasion to, so it answers without being
     * offered. Its own usage still reports it, because a command that answers states what it takes.
     */
    @Test
    void answersWithoutBeingListedAmongTheCommands(@TempDir Path workspace) {
        CommandRun run = CommandRun.inRepositoryAt(workspace);
        assertFalse(run.perform("--help").output().contains(COMMAND), run.perform("--help").output());
        assertEquals(ExitCode.COMPLETED, run.perform(COMMAND).code());
        assertTrue(run.perform(COMMAND, "--help").output().contains("Usage: adocent " + COMMAND));
    }

    @Test
    void writesTheScriptToStandardOutputAndCompletes(@TempDir Path workspace) {
        Outcome outcome = CommandRun.inRepositoryAt(workspace).perform("completion");
        assertEquals(ExitCode.COMPLETED, outcome.code());
        assertTrue(outcome.output().contains("_complete_adocent"), outcome.output());
        assertTrue(outcome.diagnostics().isEmpty(), outcome.diagnostics());
    }

    /*
     * The command answers for the grammar the JAR carries rather than for a repository, so it is
     * asked outside one and expected to answer just the same.
     */
    @Test
    @SneakyThrows
    void writesTheScriptOutsideAProjectRepository(@TempDir Path workspace) {
        Path elsewhere = Files.createDirectories(workspace.resolve("elsewhere"));
        Outcome outcome = new CommandRun(elsewhere).perform("completion");
        assertEquals(ExitCode.COMPLETED, outcome.code());
        assertFalse(outcome.silentOnStandardOutput());
    }
}
