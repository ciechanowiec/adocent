package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

class LintCommandTest {

    private static final String DOCUMENT = "README.adoc";

    /*
     * One sentence one built-in rule objects to once, and nothing else in the run objects to at all,
     * so every test here reads exactly the finding it is about.
     */
    private static final String PROSE = """
        = Title

        The report is not ready.
        """;

    /*
     * Where the one finding stands: the third line, at the first letter of the contraction.
     */
    private static final int LINE = 3;

    private static final int COLUMN = 12;

    private static final String CLEAN = """
        = Title

        The client asked for a report.
        """;

    @Test
    void writesAnEmptyArrayWhenNothingIsFound(@TempDir Path workspace) {
        CommandRun run = prepared(workspace);
        run.document(DOCUMENT, CLEAN);
        Outcome outcome = linted(run);
        assertEquals(ExitCode.COMPLETED, outcome.code());
        assertEquals(0, parsed(outcome).size());
    }

    @Test
    void writesEveryFieldOfAFinding(@TempDir Path workspace) {
        JsonNode finding = parsed(linted(prepared(workspace))).get(0);
        assertEquals(DOCUMENT, finding.get("path").asString());
        assertEquals("English.Contractions", finding.get("rule").asString());
        assertEquals(
            "'is not' writes out in full what a reader speaks as 'isn't'", finding.get("message").asString()
        );
        assertEquals(LINE, finding.get("line").asInt());
        assertEquals(COLUMN, finding.get("column").asInt());
        assertEquals("error", finding.get("severity").asString());
    }

    @Test
    void endsWithTheFindingCodeWhenAnErrorFindingSurvives(@TempDir Path workspace) {
        assertEquals(ExitCode.ERROR_FINDINGS, linted(prepared(workspace)).code());
    }

    @Test
    void runsNoRuleTheConfigurationTurnedOff(@TempDir Path workspace) {
        CommandRun run = prepared(workspace);
        run.configured("rules:\n  English.Contractions: off\n" + CommandRun.FRAGMENT_RULES);
        Outcome outcome = linted(run);
        assertEquals(ExitCode.COMPLETED, outcome.code());
        assertEquals(0, parsed(outcome).size());
    }

    /*
     * A file under the adocent directory that the layout does not name belongs to the project
     * repository, and a lint run reads nothing from it, whatever it holds.
     */
    @Test
    void readsNoJavaFileUnderTheAdocentDirectory(@TempDir Path workspace) {
        CommandRun run = prepared(workspace);
        run.document(DOCUMENT, CLEAN);
        run.document(".adocent/rules/Broken.java", "public final class Broken { void broken() { return 1; } }");
        Outcome outcome = linted(run);
        assertEquals(ExitCode.COMPLETED, outcome.code());
        assertEquals(0, parsed(outcome).size());
    }

    /*
     * A test reading what a lint run found asks for the machine answer rather than the report, because
     * the answer is the contract and the report is one rendering of it. The report has readings of its
     * own, written where it is.
     */
    private static Outcome linted(CommandRun run) {
        return run.perform("lint", DOCUMENT, CommandGrammar.JSON_OPTION);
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
