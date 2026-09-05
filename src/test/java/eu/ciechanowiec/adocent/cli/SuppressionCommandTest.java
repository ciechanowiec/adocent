package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;

class SuppressionCommandTest {

    private static final String DOCUMENT = "README.adoc";

    private static final String RULE = "PartyNaming";

    private static final String IDENTIFIER = "Project.PartyNaming";

    private static final String PROSE = "The client asked for a report.";

    private static final String HEADING = "= Title\n\n";

    /*
     * The wording the included file carries. It states one sentence over two lines, so that the
     * line the include stands on does not end a sentence the line above it already ended.
     */
    private static final String CONTINUED = "The client read the report\nthat evening.\n";

    private static final String TYPOS = "LanguageTool.category.TYPOS";

    private static final String TYPOGRAPHY = "LanguageTool.category.TYPOGRAPHY";

    private static final String SPACING = "Convention.SentenceSpacing";

    @Test
    void silencesTheLineAfterANextLineDirective(@TempDir Path workspace) {
        Outcome outcome = linted(
            workspace, HEADING + "// adocent-disable-next-line %s%n%s%n".formatted(IDENTIFIER, PROSE)
        );
        assertEquals(ExitCode.COMPLETED, outcome.code());
        assertEquals(0, LintCommandTest.parsed(outcome).size());
    }

    @Test
    void silencesEveryLineOfARange(@TempDir Path workspace) {
        Outcome outcome = linted(
            workspace,
            HEADING + "// adocent-disable %s%n%s%n// adocent-enable %s%n"
                .formatted(IDENTIFIER, PROSE, IDENTIFIER)
        );
        assertEquals(ExitCode.COMPLETED, outcome.code());
        assertEquals(0, LintCommandTest.parsed(outcome).size());
    }

    /*
     * AsciiDoc reads a comment as a comment only at the start of a line, so an indented directive
     * written under a paragraph is folded into that paragraph and its text reaches the prose rules
     * as words. The two LanguageTool categories that object to those words are switched off, and so
     * is the rule that reads the period of a rule ID as a sentence boundary, because what this holds
     * is that the indented line closes the range, not what the other rules make of a rule ID.
     */
    @Test
    void readsADirectiveWrittenWithLeadingWhitespace(@TempDir Path workspace) {
        CommandRun run = LintCommandTest.prepared(workspace);
        run.rule(RULE, RuleSource.flagging(RULE, "client").text());
        run.configured(
            "rules:%n  %s: off%n  %s: off%n  %s: off%n".formatted(TYPOS, TYPOGRAPHY, SPACING)
                + CommandRun.FRAGMENT_RULES
        );
        run.document(
            DOCUMENT,
            HEADING + "// adocent-disable %s%n%s%n    // adocent-enable %s%n"
                .formatted(IDENTIFIER, PROSE, IDENTIFIER)
        );
        Outcome outcome = run.perform("lint", DOCUMENT, CommandGrammar.JSON_OPTION);
        assertEquals(ExitCode.COMPLETED, outcome.code());
        assertEquals(0, LintCommandTest.parsed(outcome).size());
    }

    @Test
    void readsEveryRuleOfACommaSeparatedList(@TempDir Path workspace) {
        CommandRun run = LintCommandTest.prepared(workspace);
        run.rule(RULE, RuleSource.flagging(RULE, "client").text());
        run.rule("Wording", RuleSource.flagging("Wording", "report").text());
        run.document(
            DOCUMENT,
            HEADING + "// adocent-disable-next-line %s, Project.Wording%n%s%n"
                .formatted(IDENTIFIER, PROSE)
        );
        Outcome outcome = run.perform("lint", DOCUMENT, CommandGrammar.JSON_OPTION);
        assertEquals(ExitCode.COMPLETED, outcome.code());
        assertEquals(0, LintCommandTest.parsed(outcome).size());
    }

    @Test
    void readsNoDirectiveInsideAListingBlock(@TempDir Path workspace) {
        Outcome outcome = linted(
            workspace,
            HEADING + "[source,text]%n----%n// adocent-enable %s%n----%n%n%s%n"
                .formatted(IDENTIFIER, PROSE)
        );
        assertEquals(ExitCode.ERROR_FINDINGS, outcome.code());
        assertEquals(1, LintCommandTest.parsed(outcome).size());
    }

    @Test
    void readsNoDirectiveInsideALiteralBlock(@TempDir Path workspace) {
        Outcome outcome = linted(
            workspace,
            HEADING + "....%n// adocent-enable %s%n....%n%n%s%n".formatted(IDENTIFIER, PROSE)
        );
        assertEquals(ExitCode.ERROR_FINDINGS, outcome.code());
        assertEquals(1, LintCommandTest.parsed(outcome).size());
    }

    /*
     * A delimiter may be drawn longer than the four characters it is shortest at, and drawing it longer
     * is how a listing block holding a listing block is written. Reading only the shortest length would
     * leave the whole of such a block read as markup, so a directive shown as an example of one would
     * be obeyed as one.
     */
    @Test
    void readsNoDirectiveInsideAListingBlockFencedWithALongerRun(@TempDir Path workspace) {
        Outcome outcome = linted(
            workspace,
            HEADING + "[source,text]%n-----%n// adocent-enable %s%n-----%n%n%s%n"
                .formatted(IDENTIFIER, PROSE)
        );
        assertEquals(ExitCode.ERROR_FINDINGS, outcome.code());
        assertEquals(1, LintCommandTest.parsed(outcome).size());
    }

    /*
     * The run that closes a block is the run that opened it, so a shorter run inside a longer block is
     * a line of the block rather than the end of it. Ending the block on it would put everything after
     * it back among the markup, directives included.
     */
    @Test
    void readsNoDirectiveAfterAShorterRunInsideALongerListingBlock(@TempDir Path workspace) {
        Outcome outcome = linted(
            workspace,
            HEADING + "[source,text]%n-----%n----%n// adocent-enable %s%n-----%n%n%s%n"
                .formatted(IDENTIFIER, PROSE)
        );
        assertEquals(ExitCode.ERROR_FINDINGS, outcome.code());
        assertEquals(1, LintCommandTest.parsed(outcome).size());
    }

    @Test
    void stopsWhenARangeIsOpenedTwice(@TempDir Path workspace) {
        Outcome outcome = linted(
            workspace,
            HEADING + "// adocent-disable %s%n// adocent-disable %s%n%s%n// adocent-enable %s%n"
                .formatted(IDENTIFIER, IDENTIFIER, PROSE, IDENTIFIER)
        );
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains("already left open"));
    }

    @Test
    void stopsWhenARangeIsEnabledWithoutBeingOpened(@TempDir Path workspace) {
        Outcome outcome = linted(
            workspace, HEADING + "// adocent-enable %s%n%s%n".formatted(IDENTIFIER, PROSE)
        );
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains("which no open range disables"));
    }

    @Test
    void stopsWhenARangeIsLeftOpenAtTheEndOfTheFile(@TempDir Path workspace) {
        Outcome outcome = linted(
            workspace, HEADING + "// adocent-disable %s%n%s%n".formatted(IDENTIFIER, PROSE)
        );
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains("still open"));
    }

    @Test
    void stopsWhenADirectiveNamesAnUnknownRule(@TempDir Path workspace) {
        Outcome outcome = linted(
            workspace, HEADING + "// adocent-disable-next-line Project.Missing%n%s%n".formatted(PROSE)
        );
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains("which is no rule of this run"));
    }

    @Test
    void stopsWhenADirectiveNamesNoRule(@TempDir Path workspace) {
        Outcome outcome = linted(
            workspace, HEADING + "// adocent-disable-next-line%n%s%n".formatted(PROSE)
        );
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains("names no rule"));
    }

    @Test
    void stopsWhenASuppressionSilencesNoFinding(@TempDir Path workspace) {
        Outcome outcome = linted(
            workspace,
            HEADING + "// adocent-disable-next-line %s%nNothing is wrong here.%n%n%s%n"
                .formatted(IDENTIFIER, PROSE)
        );
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains("silences no finding"));
    }

    @Test
    void stopsWhenASuppressionNamesARuleTheConfigurationTurnedOff(@TempDir Path workspace) {
        CommandRun run = LintCommandTest.prepared(workspace);
        run.rule(RULE, RuleSource.flagging(RULE, "client").text());
        run.configured("rules:%n  %s: off%n".formatted(IDENTIFIER));
        run.document(
            DOCUMENT,
            HEADING + "// adocent-disable-next-line %s%n%s%n".formatted(IDENTIFIER, PROSE)
        );
        Outcome outcome = run.perform("lint", DOCUMENT, CommandGrammar.JSON_OPTION);
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains("silences no finding"));
    }

    @Test
    void stopsARangeAtTheEndOfTheFileThatOpenedIt(@TempDir Path workspace) {
        CommandRun run = LintCommandTest.prepared(workspace);
        run.rule(RULE, RuleSource.flagging(RULE, "client").text());
        run.document("chapter.adoc", CONTINUED);
        run.document(
            DOCUMENT,
            HEADING + "// adocent-disable %s%n%s%ninclude::chapter.adoc[]%n// adocent-enable %s%n"
                .formatted(IDENTIFIER, PROSE, IDENTIFIER)
        );
        Outcome outcome = run.perform("lint", DOCUMENT, CommandGrammar.JSON_OPTION);
        JsonNode written = LintCommandTest.parsed(outcome);
        assertEquals(1, written.size());
        assertEquals("chapter.adoc", written.get(0).get("path").asString());
    }

    private static Outcome linted(Path workspace, CharSequence content) {
        CommandRun run = LintCommandTest.prepared(workspace);
        run.rule(RULE, RuleSource.flagging(RULE, "client").text());
        run.document(DOCUMENT, content);
        return run.perform("lint", DOCUMENT, CommandGrammar.JSON_OPTION);
    }
}
