package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

class LintCommandTest {

    private static final String DOCUMENT = "README.adoc";

    private static final String PROSE = """
        = Title

        The client asked for a report.
        """;

    private static final String RULE = "PartyNaming";

    private static final String WORD = "client";

    private static final String TRANSLATED = "README.pl.adoc";

    /*
     * A Polish document carries Polish prose, because the LanguageTool spelling rule of the document
     * language runs alongside the custom rule under test and objects to every English word it reads.
     * The word the custom rule flags is therefore a Polish one, so that the rule staying silent is
     * the rule not running rather than the rule finding nothing.
     */
    private static final String TRANSLATED_PROSE = """
        = Raport

        Klient czyta raport.
        """;

    private static final String TRANSLATED_WORD = "Klient";

    @Test
    void writesAnEmptyArrayWhenNothingIsFound(@TempDir Path workspace) {
        CommandRun run = prepared(workspace);
        run.rule(RULE, RuleSource.silent(RULE).text());
        Outcome outcome = linted(run);
        assertEquals(ExitCode.COMPLETED, outcome.code());
        assertEquals(0, parsed(outcome).size());
    }

    @Test
    void writesEveryFieldOfAFinding(@TempDir Path workspace) {
        CommandRun run = prepared(workspace);
        run.rule(RULE, RuleSource.flagging(RULE, WORD).text());
        JsonNode finding = parsed(linted(run)).get(0);
        assertEquals(DOCUMENT, finding.get("path").asString());
        assertEquals("Project.PartyNaming", finding.get("rule").asString());
        assertEquals("Avoid 'client'.", finding.get("message").asString());
        assertEquals(3, finding.get("line").asInt());
        assertEquals(1, finding.get("column").asInt());
        assertEquals("error", finding.get("severity").asString());
    }

    @Test
    void endsWithTheFindingCodeWhenAnErrorFindingSurvives(@TempDir Path workspace) {
        CommandRun run = prepared(workspace);
        run.rule(RULE, RuleSource.flagging(RULE, WORD).text());
        assertEquals(ExitCode.ERROR_FINDINGS, linted(run).code());
    }

    @Test
    void endsWithoutFinishingWhenARuleThrowsWhileChecking(@TempDir Path workspace) {
        CommandRun run = prepared(workspace);
        run.rule(RULE, RuleSource.throwing(RULE).text());
        Outcome outcome = linted(run);
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains("broken rule"));
    }

    @Test
    void writesNoJsonWhenARuleThrowsWhileChecking(@TempDir Path workspace) {
        CommandRun run = prepared(workspace);
        run.rule(RULE, RuleSource.throwing(RULE).text());
        Outcome outcome = linted(run);
        assertTrue(outcome.silentOnStandardOutput());
        assertEquals(1, outcome.diagnosticLines());
    }

    @Test
    void reportsACompilationErrorWithItsPathLineAndColumn(@TempDir Path workspace) {
        CommandRun run = prepared(workspace);
        run.rule(RULE, "public final class %s { void broken() { return 1; } }".formatted(RULE));
        Outcome outcome = linted(run);
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains(".adocent/rules/PartyNaming.java:1:"));
    }

    @Test
    void compilesARuleTheConfigurationTurnedOff(@TempDir Path workspace) {
        CommandRun run = prepared(workspace);
        run.rule(RULE, "public final class %s { void broken() { return 1; } }".formatted(RULE));
        run.configured("rules:\n  Project.PartyNaming: off\n");
        assertEquals(ExitCode.FAILED, linted(run).code());
    }

    @Test
    void runsNoRuleTheConfigurationTurnedOff(@TempDir Path workspace) {
        CommandRun run = prepared(workspace);
        run.rule(RULE, RuleSource.flagging(RULE, WORD).text());
        run.configured("rules:\n  Project.PartyNaming: off\n" + CommandRun.FRAGMENT_RULES);
        Outcome outcome = linted(run);
        assertEquals(ExitCode.COMPLETED, outcome.code());
        assertEquals(0, parsed(outcome).size());
    }

    @Test
    void runsNoRuleThatDoesNotDeclareTheDocumentLanguage(@TempDir Path workspace) {
        CommandRun run = prepared(workspace);
        run.document(TRANSLATED, TRANSLATED_PROSE);
        run.rule(RULE, RuleSource.englishOnly(RULE, TRANSLATED_WORD).text());
        Outcome outcome = linted(run, TRANSLATED);
        assertEquals(ExitCode.COMPLETED, outcome.code());
        assertEquals(0, parsed(outcome).size());
    }

    @Test
    void refusesTwoRulesDeclaringOneRuleId(@TempDir Path workspace) {
        CommandRun run = prepared(workspace);
        run.rule(RULE, RuleSource.silent(RULE).text());
        run.rule("Twin", RuleSource.silent(RULE).text().replace("class " + RULE, "class Twin"));
        Outcome outcome = linted(run);
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains("Two custom rules declare"));
    }

    @Test
    void refusesAFileUnderTheRulesDirectoryThatIsNoRule(@TempDir Path workspace) {
        CommandRun run = prepared(workspace);
        run.file(".adocent/rules/notes.txt");
        Outcome outcome = linted(run);
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains("which is not a custom rule file"));
    }

    @Test
    void refusesASubdirectoryUnderTheRulesDirectory(@TempDir Path workspace) {
        CommandRun run = prepared(workspace);
        run.file(".adocent/rules/nested/Kept.java");
        Outcome outcome = linted(run);
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains("may hold none"));
    }

    @Test
    void refusesARuleClassThatIsNotFinal(@TempDir Path workspace) {
        CommandRun run = prepared(workspace);
        run.rule(RULE, RuleSource.silent(RULE).text().replace("public final class", "public class"));
        Outcome outcome = linted(run);
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains("not public and final"));
    }

    @Test
    void refusesARuleDeclaringAnIdOutsideTheProjectGroup(@TempDir Path workspace) {
        CommandRun run = prepared(workspace);
        run.rule(RULE, RuleSource.silent(RULE).text().replace("\"Project\"", "\"Prose\""));
        Outcome outcome = linted(run);
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains("Project.<PascalCaseName>"));
    }

    static Outcome linted(CommandRun run) {
        return linted(run, DOCUMENT);
    }

    /*
     * A test reading what a lint run found asks for the machine answer rather than the report, because
     * the answer is the contract and the report is one rendering of it. The report has readings of its
     * own, written where it is.
     */
    static Outcome linted(CommandRun run, String document) {
        return run.perform("lint", document, CommandGrammar.JSON_OPTION);
    }

    static CommandRun prepared(Path workspace) {
        CommandRun run = CommandRun.inRepositoryAt(workspace).initialized();
        run.withoutFragmentRules();
        run.document(DOCUMENT, PROSE);
        return run;
    }

    static JsonNode parsed(Outcome outcome) {
        return new ObjectMapper().readTree(outcome.output());
    }
}
