package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RuleCommandTest {

    private static final String RULE = "PartyNaming";

    private static final String CREATED = ".adocent/rules/PartyNaming.java";

    private static final String DOCUMENT = "README.adoc";

    @Test
    void namesItselfTheWayTheGrammarWritesIt() {
        assertEquals("rule api", new RuleApiRequest().description());
        assertEquals("rule create %s".formatted(RULE), new RuleCreateRequest(RULE).description());
    }

    @Test
    void writesTheApiWithoutAProjectRepository(@TempDir Path workspace) {
        Outcome outcome = api(workspace);
        assertEquals(ExitCode.COMPLETED, outcome.code());
        assertTrue(outcome.output().contains("public interface Rule"));
    }

    @Test
    void writesTheApiWithOneCompleteExample(@TempDir Path workspace) {
        String written = api(workspace).output();
        assertTrue(written.contains("public final class PartyNaming implements Rule"));
        assertTrue(written.contains("RuleDescriptor descriptor();"));
    }

    @Test
    void writesTheApiWithoutNamingAnAsciidoctorType(@TempDir Path workspace) {
        String written = api(workspace).output();
        assertTrue(written.lines().noneMatch(line -> line.contains("org.asciidoctor")));
        assertTrue(written.lines().noneMatch(line -> line.contains("languagetool")));
    }

    @Test
    @SneakyThrows
    void createsARuleFileCarryingTheGivenName(@TempDir Path workspace) {
        CommandRun run = CommandRun.inRepositoryAt(workspace).initialized();
        Outcome outcome = created(run, RULE);
        assertEquals(ExitCode.COMPLETED, outcome.code());
        assertTrue(
            Files.readString(workspace.resolve(CREATED)).contains("class PartyNaming implements Rule")
        );
    }

    @Test
    void createsARuleFileThatCompilesWithoutEdits(@TempDir Path workspace) {
        CommandRun run = CommandRun.inRepositoryAt(workspace).initialized();
        run.withoutFragmentRules();
        run.document(DOCUMENT, "= Title\n\nNothing here needs a change.\n");
        created(run, RULE);
        Outcome outcome = LintCommandTest.linted(run);
        assertEquals(ExitCode.COMPLETED, outcome.code());
        assertEquals(0, LintCommandTest.parsed(outcome).size());
    }

    @Test
    void createsARuleFileCarryingPlaceholderBehavior(@TempDir Path workspace) {
        CommandRun run = CommandRun.inRepositoryAt(workspace).initialized();
        run.document(DOCUMENT, "= Title\n\nREPLACE THIS PLACEHOLDER is here.\n");
        created(run, RULE);
        Outcome outcome = LintCommandTest.linted(run);
        assertEquals(ExitCode.ERROR_FINDINGS, outcome.code());
        assertEquals("Project.PartyNaming", LintCommandTest.parsed(outcome).get(0).get("rule").asString());
    }

    @Test
    void refusesToOverwriteAnExistingPath(@TempDir Path workspace) {
        CommandRun run = CommandRun.inRepositoryAt(workspace).initialized();
        created(run, RULE);
        Outcome outcome = created(run, RULE);
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains("overwrites no existing path"));
    }

    @Test
    void refusesARuleNameThatIsNotPascalCase(@TempDir Path workspace) {
        CommandRun run = CommandRun.inRepositoryAt(workspace).initialized();
        Outcome outcome = created(run, "party-naming");
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains("is not a PascalCase name"));
    }

    @Test
    void refusesToCreateARuleOutsideAnInitializedRepository(@TempDir Path workspace) {
        Outcome outcome = created(CommandRun.inRepositoryAt(workspace), RULE);
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains("controlled file"), outcome.diagnostics());
        assertTrue(outcome.diagnostics().contains("Run adocent init"), outcome.diagnostics());
    }

    private static Outcome api(Path workspace) {
        return new CommandRun(workspace).perform("rule", "api");
    }

    private static Outcome created(CommandRun run, String name) {
        return run.perform("rule", "create", name);
    }
}
