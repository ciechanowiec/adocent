package eu.ciechanowiec.adocent.cli.lint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.cli.CommandGrammar;
import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.ExitCode;
import eu.ciechanowiec.adocent.cli.Outcome;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import eu.ciechanowiec.adocent.cli.project.ProseProject;
import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

class SuppressionCommandTest {

    private static final String DOCUMENT = "README.adoc";

    private static final String IDENTIFIER = "English.Contractions";

    private static final String PROSE = "The report is not ready.";

    private static final String HEADING = "= Title\n\n";

    /*
     * The wording the included file carries. It states one sentence over two lines, so that the
     * line the include stands on does not end a sentence the line above it already ended.
     */
    private static final String CONTINUED = "The draft is not the report\nit replaced.\n";

    /*
     * The rule that reports a paragraph written over source lines. A test whose paragraph runs on to
     * an indented directive or into an included file is about the suppression, not about the break.
     */
    private static final String BREAK = "Markup.ParagraphLineBreak";

    private static final String TYPOS = "LanguageTool.category.TYPOS";

    private static final String TYPOGRAPHY = "LanguageTool.category.TYPOGRAPHY";

    private static final String SPACING = "Convention.SentenceSpacing";

    @Test
    void silencesTheLineAfterANextLineDirective(@TempDir Path workspace) {
        Outcome outcome = linted(
            workspace, HEADING + "// adocent-disable-next-line %s%n%s%n".formatted(IDENTIFIER, PROSE)
        );
        assertEquals(ExitCode.COMPLETED, outcome.code());
        assertEquals(0, LintAnswer.parsed(outcome).size());
    }

    @Test
    void silencesEveryLineOfARange(@TempDir Path workspace) {
        Outcome outcome = linted(
            workspace,
            HEADING + "// adocent-disable %s%n%s%n// adocent-enable %s%n"
                .formatted(IDENTIFIER, PROSE, IDENTIFIER)
        );
        assertEquals(ExitCode.COMPLETED, outcome.code());
        assertEquals(0, LintAnswer.parsed(outcome).size());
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
        CommandRun run = ProseProject.prepared(workspace);
        run.configured(
            "rules:%n  %s: off%n  %s: off%n  %s: off%n  %s: off%n".formatted(TYPOS, TYPOGRAPHY, SPACING, BREAK)
                + CommandRun.FRAGMENT_RULES
        );
        run.document(
            DOCUMENT,
            HEADING + "// adocent-disable %s%n%s%n    // adocent-enable %s%n"
                .formatted(IDENTIFIER, PROSE, IDENTIFIER)
        );
        Outcome outcome = run.perform("lint", DOCUMENT, CommandGrammar.JSON_OPTION);
        assertEquals(ExitCode.COMPLETED, outcome.code());
        assertEquals(0, LintAnswer.parsed(outcome).size());
    }

    @Test
    void readsEveryRuleOfACommaSeparatedList(@TempDir Path workspace) {
        CommandRun run = ProseProject.prepared(workspace);
        run.document(
            DOCUMENT,
            HEADING + "// adocent-disable-next-line %s, Prose.TooWordy%nThe report is not ready to utilize.%n"
                .formatted(IDENTIFIER)
        );
        Outcome outcome = run.perform("lint", DOCUMENT, CommandGrammar.JSON_OPTION);
        assertEquals(ExitCode.COMPLETED, outcome.code());
        assertEquals(0, LintAnswer.parsed(outcome).size());
    }

    @Test
    void readsNoDirectiveInsideAListingBlock(@TempDir Path workspace) {
        Outcome outcome = linted(
            workspace,
            HEADING + "[source,text]%n----%n// adocent-enable %s%n----%n%n%s%n"
                .formatted(IDENTIFIER, PROSE)
        );
        assertEquals(ExitCode.ERROR_FINDINGS, outcome.code());
        assertEquals(1, LintAnswer.parsed(outcome).size());
    }

    @Test
    void readsNoDirectiveInsideALiteralBlock(@TempDir Path workspace) {
        Outcome outcome = linted(
            workspace,
            HEADING + "....%n// adocent-enable %s%n....%n%n%s%n".formatted(IDENTIFIER, PROSE)
        );
        assertEquals(ExitCode.ERROR_FINDINGS, outcome.code());
        assertEquals(1, LintAnswer.parsed(outcome).size());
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
        assertEquals(1, LintAnswer.parsed(outcome).size());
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
        assertEquals(1, LintAnswer.parsed(outcome).size());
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
            workspace, HEADING + "// adocent-disable-next-line Prose.Missing%n%s%n".formatted(PROSE)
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
        CommandRun run = ProseProject.prepared(workspace);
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
        CommandRun run = ProseProject.prepared(workspace);
        run.configured("rules:%n  %s: off%n".formatted(BREAK) + CommandRun.FRAGMENT_RULES);
        run.document("chapter.adoc", CONTINUED);
        run.document(
            DOCUMENT,
            HEADING + "// adocent-disable %s%n%s%ninclude::chapter.adoc[]%n// adocent-enable %s%n"
                .formatted(IDENTIFIER, PROSE, IDENTIFIER)
        );
        Outcome outcome = run.perform("lint", DOCUMENT, CommandGrammar.JSON_OPTION);
        JsonNode written = LintAnswer.parsed(outcome);
        assertEquals(1, written.size());
        assertEquals("chapter.adoc", written.get(0).get("path").asString());
    }

    /*
     * A comment line between a list continuation and the block it attaches would detach the block, so
     * the title of an attached example is reached by the attribute form, which names its rules quoted.
     * The run would stop if either rule raised nothing there, so finishing proves both were silenced.
     */
    @Test
    void silencesEveryQuotedRuleOfAnAttributeOnTheTitleOfAnAttachedBlock(@TempDir Path workspace) {
        Outcome outcome = linted(
            workspace,
            HEADING + ". The first step is ready.%n+%n[adocent-disable-next-line=\"%s, Prose.Repetition\"]%n"
                .formatted(IDENTIFIER)
                + ".The gate is is not open%n====%nThe second step is ready.%n====%n".formatted()
        );
        assertNotEquals(ExitCode.FAILED, outcome.code(), outcome.diagnostics());
        LintAnswer.parsed(outcome).forEach(
            finding -> assertTrue(
                Set.of(IDENTIFIER, "Prose.Repetition").stream().noneMatch(finding.get("rule").asString()::equals),
                finding.toString()
            )
        );
    }

    @Test
    void stopsWhenAnAttributeSuppressionSilencesNoFinding(@TempDir Path workspace) {
        Outcome outcome = linted(
            workspace,
            HEADING + "[adocent-disable-next-line=\"%s\"]%n.Nothing is wrong here%n====%n%s%n====%n"
                .formatted(IDENTIFIER, "The report is ready.")
        );
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains("silences no finding"));
    }

    /*
     * Only the next-line directive has an attribute form, and only with its rules quoted, because an
     * unquoted list would keep its first rule and leave the rest as attributes of their own.
     */
    @ParameterizedTest
    @ValueSource(
        strings = {
            "[adocent-disable=\"English.Contractions\"]",
            "[adocent-disable-next-line=English.Contractions, Prose.Repetition]"
        }
    )
    void stopsAtAnAttributeThatIsNoQuotedNextLineDirective(String attribute, @TempDir Path workspace) {
        Outcome outcome = linted(workspace, HEADING + attribute + "%n%s%n".formatted(PROSE));
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains("attribute at"), outcome.diagnostics());
    }

    private static Outcome linted(Path workspace, CharSequence content) {
        CommandRun run = ProseProject.prepared(workspace);
        run.document(DOCUMENT, content);
        return run.perform("lint", DOCUMENT, CommandGrammar.JSON_OPTION);
    }
}
