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
 * The commands over a project that stands below the top of its Git repository. The project a command
 * works on is the one of the document it names, wherever in the repository it was run.
 */
class NestedProjectCommandTest {

    private static final String INIT = "init";

    private static final String LINT = "lint";

    private static final String DOCUMENT = "README.adoc";

    private static final String NESTED_DOCUMENT = "docs/README.adoc";

    private static final String BROKEN_CONFIGURATION = "unknown: true\n";

    @Test
    void lintsTheStarterFromInsideTheProjectAndFromAboveIt(@TempDir Path workspace) {
        CommandRun above = CommandRun.inRepositoryAt(workspace);
        CommandRun inside = initializedIn(workspace);
        assertEquals(ExitCode.COMPLETED, inside.perform(LINT, DOCUMENT).code());
        assertEquals(ExitCode.COMPLETED, above.perform(LINT, NESTED_DOCUMENT).code());
    }

    @Test
    void convertsUnderTheSettingsOfTheProjectOfTheDocument(@TempDir Path workspace) {
        CommandRun above = CommandRun.inRepositoryAt(workspace).initialized();
        above.configured(BROKEN_CONFIGURATION);
        initializedIn(workspace);
        completed(above.perform("convert", NESTED_DOCUMENT, "--to", "html"));
        assertTrue(Files.isRegularFile(workspace.resolve("docs/README.html")));
        assertEquals(ExitCode.FAILED, above.perform(LINT, DOCUMENT).code());
    }

    @Test
    void readsTheRulesOfTheProjectAroundTheWorkingDirectory(@TempDir Path workspace) {
        CommandRun above = CommandRun.inRepositoryAt(workspace).initialized();
        CommandRun inside = initializedIn(workspace);
        inside.configured(BROKEN_CONFIGURATION);
        completed(above.perform(CommandGrammar.RULES));
        assertEquals(ExitCode.FAILED, inside.perform(CommandGrammar.RULES).code());
    }

    @Test
    void reportsTheProjectAroundTheOneItSetsUp(@TempDir Path workspace) {
        CommandRun.inRepositoryAt(workspace).initialized();
        Outcome outcome = new CommandRun(nestedIn(workspace)).perform(INIT);
        completed(outcome);
        assertTrue(outcome.output().contains("apart from the project in " + workspace), outcome.output());
    }

    @Test
    void stopsAtAFileOutsideTheProject(@TempDir Path workspace) {
        CommandRun above = CommandRun.inRepositoryAt(workspace);
        CommandRun inside = initializedIn(workspace);
        above.document("shared.adoc");
        inside.withoutFragmentRules();
        inside.document(DOCUMENT, "= Title\n\ninclude::../shared.adoc[]\n");
        Outcome outcome = inside.perform(LINT, DOCUMENT);
        String written = outcome.output() + outcome.diagnostics();
        assertTrue(written.contains("leaves the project directory"), written);
    }

    /*
     * The instruction names the project root, because the command would set up another project in the
     * directory below it that the author may be standing in.
     */
    @Test
    @SneakyThrows
    void namesTheDirectoryToSynchronize(@TempDir Path workspace) {
        CommandRun.inRepositoryAt(workspace);
        initializedIn(workspace);
        Path nested = workspace.resolve("docs");
        Files.writeString(nested.resolve(".gitattributes"), "changed\n");
        Path chapters = Files.createDirectory(nested.resolve("chapters"));
        CommandRun run = new CommandRun(chapters);
        run.document("one.adoc");
        Outcome outcome = run.perform(LINT, "one.adoc");
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains("Run 'adocent init' in " + nested), outcome.diagnostics());
    }

    @Test
    @SneakyThrows
    void reportsAProjectThatLostItsSettingsRatherThanUsingThoseAroundIt(@TempDir Path workspace) {
        CommandRun above = CommandRun.inRepositoryAt(workspace).initialized();
        initializedIn(workspace);
        Files.delete(workspace.resolve("docs/.adocent/adocent.yaml"));
        Outcome outcome = above.perform(LINT, NESTED_DOCUMENT);
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains(".adocent/adocent.yaml"), outcome.diagnostics());
    }

    @ParameterizedTest
    @ValueSource(strings = {"init", "lint README.adoc", "rules"})
    @SneakyThrows
    void worksBelowATopCarryingARefusedPath(String command, @TempDir Path workspace) {
        CommandRun above = CommandRun.inRepositoryAt(workspace);
        CommandRun inside = initializedIn(workspace);
        Files.createDirectory(workspace.resolve(".vale"));
        completed(inside.perform(command.split(" ")));
        completed(above.perform(LINT, NESTED_DOCUMENT));
        assertFalse(Files.exists(workspace.resolve(".adocent")));
    }

    private static void completed(Outcome outcome) {
        assertEquals(ExitCode.COMPLETED, outcome.code(), outcome.output() + outcome.diagnostics());
    }

    private static CommandRun initializedIn(Path workspace) {
        return new CommandRun(nestedIn(workspace)).initialized();
    }

    @SneakyThrows
    private static Path nestedIn(Path workspace) {
        return Files.createDirectory(workspace.resolve("docs"));
    }
}
