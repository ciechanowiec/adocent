package eu.ciechanowiec.adocent.cli.lint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.cli.CommandGrammar;
import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.ExitCode;
import eu.ciechanowiec.adocent.cli.Outcome;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import eu.ciechanowiec.adocent.cli.project.ProseProject;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

class LintCommandTest {

    private static final String DOCUMENT = ProseProject.DOCUMENT;

    /*
     * Where the one finding of the prepared prose stands: the third line, at the first letter of the contraction.
     */
    private static final int LINE = 3;

    private static final int COLUMN = 12;

    private static final String CLEAN = """
        = Title

        The client asked for a report.
        """;

    @Test
    void writesAnEmptyArrayWhenNothingIsFound(@TempDir Path workspace) {
        CommandRun run = ProseProject.prepared(workspace);
        run.document(DOCUMENT, CLEAN);
        Outcome outcome = linted(run);
        assertEquals(ExitCode.COMPLETED, outcome.code());
        assertEquals(0, LintAnswer.parsed(outcome).size());
    }

    /*
     * The answer says what the run read and ran beside what it found, so an empty list of findings
     * still tells a reader that one sentence of six words was looked at.
     */
    @Test
    void writesWhatTheRunReadAndRan(@TempDir Path workspace) {
        CommandRun run = ProseProject.prepared(workspace);
        run.document(DOCUMENT, CLEAN);
        JsonNode answer = new ObjectMapper().readTree(linted(run).output());
        assertEquals(DOCUMENT, answer.get("document").asString());
        assertEquals("en", answer.get("language").asString());
        assertEquals(1, answer.get("pages").asInt());
        assertTrue(answer.get("rules").asInt() > 0, answer.toString());
        assertEquals(6, answer.get("words").asInt());
        assertEquals(1, answer.get("sentences").asInt());
    }

    @Test
    void writesEveryFieldOfAFinding(@TempDir Path workspace) {
        JsonNode finding = LintAnswer.parsed(linted(ProseProject.prepared(workspace))).get(0);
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
        assertEquals(ExitCode.ERROR_FINDINGS, linted(ProseProject.prepared(workspace)).code());
    }

    @Test
    void runsNoRuleTheConfigurationTurnedOff(@TempDir Path workspace) {
        CommandRun run = ProseProject.prepared(workspace);
        run.configured("rules:\n  English.Contractions: off\n" + CommandRun.FRAGMENT_RULES);
        Outcome outcome = linted(run);
        assertEquals(ExitCode.COMPLETED, outcome.code());
        assertEquals(0, LintAnswer.parsed(outcome).size());
    }

    /*
     * A highlighter request of the DOCX writer travels in a document attribute of these names, and a
     * document setting them itself is no request.
     */
    @Test
    void lintsADocumentSettingTheAttributesAHighlighterRequestTravelsIn(@TempDir Path workspace) {
        CommandRun run = ProseProject.prepared(workspace);
        run.document(
            DOCUMENT, CLEAN.replace("= Title\n", "= Title\n:adocent-code-lexing: x\n:adocent-theme-reading: y\n")
        );
        Outcome outcome = linted(run);
        assertEquals(ExitCode.COMPLETED, outcome.code(), outcome.diagnostics());
        assertEquals(0, LintAnswer.parsed(outcome).size());
    }

    /*
     * Additional resource files belong to the project, and lint does not interpret them as rules.
     */
    @Test
    void readsNoJavaFileUnderAResourceDirectory(@TempDir Path workspace) {
        CommandRun run = ProseProject.prepared(workspace);
        run.document(DOCUMENT, CLEAN);
        run.document(
            ".adocent/resources/sources/Broken.java", "public final class Broken { void broken() { return 1; } }"
        );
        Outcome outcome = linted(run);
        assertEquals(ExitCode.COMPLETED, outcome.code());
        assertEquals(0, LintAnswer.parsed(outcome).size());
    }

    /*
     * A test reading what a lint run found asks for the machine answer rather than the report, because
     * the answer is the contract and the report is one rendering of it. The report has readings of its
     * own, written where it is.
     */
    private static Outcome linted(CommandRun run) {
        return run.perform("lint", DOCUMENT, CommandGrammar.JSON_OPTION);
    }
}
