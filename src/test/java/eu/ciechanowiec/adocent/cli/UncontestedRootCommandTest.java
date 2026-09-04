package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/*
 * The refused repository root, read over the commands rather than over the reading itself. Which
 * commands the refusal reaches is what this is about: the commands that work on the repository stop,
 * and the commands that answer about adocent itself keep answering, because the author who has to be
 * told what to remove is the one standing in the repository that carries it.
 */
class UncontestedRootCommandTest {

    private static final String DOCUMENT = "README.adoc";

    private static final String DIRECTORY_PATH = ".vale";

    private static final String FILE_PATH = "vale.ini";

    @ParameterizedTest
    @ValueSource(
        strings = {"init", "lint README.adoc", "convert README.adoc --to html", "rules",
            "rule create PartyNaming"}
    )
    void refusesEveryCommandThatWorksOnARootCarryingTheRefusedDirectory(
        String command, @TempDir Path workspace
    ) {
        Outcome outcome = contestedByDirectory(workspace).perform(command.split(" "));
        assertEquals(ExitCode.FAILED, outcome.code(), outcome.diagnostics());
        assertTrue(outcome.diagnostics().contains(DIRECTORY_PATH), outcome.diagnostics());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"init", "lint README.adoc", "convert README.adoc --to html", "rules",
            "rule create PartyNaming"}
    )
    void refusesEveryCommandThatWorksOnARootCarryingTheRefusedFile(
        String command, @TempDir Path workspace
    ) {
        Outcome outcome = contestedByFile(workspace).perform(command.split(" "));
        assertEquals(ExitCode.FAILED, outcome.code(), outcome.diagnostics());
        assertTrue(outcome.diagnostics().contains(FILE_PATH), outcome.diagnostics());
    }

    /*
     * A refused run is a run that did not finish, and it reports as one: the exit code adocent gives
     * for that, one line naming what to remove, and nothing at all where output would have gone.
     */
    @Test
    void reportsTheRefusalAsARunThatDidNotFinish(@TempDir Path workspace) {
        Outcome outcome = contestedByDirectory(workspace).perform(CommandGrammar.RULES);
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.silentOnStandardOutput(), outcome.output());
        assertEquals(1, outcome.diagnosticLines(), outcome.diagnostics());
    }

    @Test
    void leavesEveryCommandThatWorksOnNoRepositoryStanding(@TempDir Path workspace) {
        CommandRun run = contestedByDirectory(workspace);
        assertEquals(ExitCode.COMPLETED, run.perform("--version").code());
        assertEquals(ExitCode.COMPLETED, run.perform("rule", "api").code());
    }

    @ParameterizedTest
    @ValueSource(strings = {"init", "lint", "convert", "rules"})
    void leavesTheHelpOfEveryRefusedCommandStanding(String command, @TempDir Path workspace) {
        Outcome outcome = contestedByDirectory(workspace).perform(command, "--help");
        assertEquals(ExitCode.COMPLETED, outcome.code(), outcome.diagnostics());
        assertTrue(outcome.output().contains(command), outcome.output());
    }

    @Test
    void leavesTheHelpOfARuleCommandStanding(@TempDir Path workspace) {
        Outcome outcome = contestedByDirectory(workspace).perform("rule", "create", "--help");
        assertEquals(ExitCode.COMPLETED, outcome.code(), outcome.diagnostics());
        assertFalse(outcome.output().isEmpty());
    }

    /*
     * The root is read before the controlled files are, so an author whose repository carries both a
     * refused path and no initialization is told about the path rather than sent to run an
     * initialization that would be refused too.
     */
    @Test
    @SneakyThrows
    void refusesBeforeTheControlledFilesAreCompared(@TempDir Path workspace) {
        CommandRun run = CommandRun.inRepositoryAt(workspace);
        Files.createDirectory(workspace.resolve(DIRECTORY_PATH));
        Outcome outcome = run.perform("rule", "create", "PartyNaming");
        assertEquals(ExitCode.FAILED, outcome.code(), outcome.diagnostics());
        assertTrue(outcome.diagnostics().contains(DIRECTORY_PATH), outcome.diagnostics());
        assertFalse(outcome.diagnostics().contains("adocent init"), outcome.diagnostics());
    }

    /*
     * A working directory belonging to no repository has no root to read, so the diagnostic such a run
     * already gave is the one it still gives.
     */
    @Test
    void namesTheAbsentRepositoryTheWayItAlreadyDid(@TempDir Path workspace) {
        Outcome outcome = new CommandRun(workspace).perform(CommandGrammar.RULES);
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains("Git repository"), outcome.diagnostics());
    }

    /*
     * The arguments are resolved before the root is read, so a run that wrote an argument adocent
     * cannot act on is told about the argument. Naming the root first would answer a question the
     * author did not manage to ask.
     */
    @Test
    void namesTheArgumentProblemBeforeTheRefusedRoot(@TempDir Path workspace) {
        CommandRun run = contestedByDirectory(workspace);
        run.document("notes.txt", "Notes\n");
        Outcome outcome = run.perform(CommandGrammar.LINT, "notes.txt");
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains("names no document"), outcome.diagnostics());
        assertFalse(outcome.diagnostics().contains(DIRECTORY_PATH), outcome.diagnostics());
    }

    @SneakyThrows
    private static CommandRun contestedByDirectory(Path workspace) {
        CommandRun run = prepared(workspace);
        Files.createDirectory(workspace.resolve(DIRECTORY_PATH));
        return run;
    }

    private static CommandRun contestedByFile(Path workspace) {
        CommandRun run = prepared(workspace);
        run.file(FILE_PATH);
        return run;
    }

    /*
     * The refused path is written last, so that the initialization the repository needs is performed
     * while the root still stands and nothing but the refused path is left standing against the run.
     */
    private static CommandRun prepared(Path workspace) {
        CommandRun run = CommandRun.inRepositoryAt(workspace).initialized();
        run.document(DOCUMENT);
        return run;
    }
}
