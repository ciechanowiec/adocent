package eu.ciechanowiec.adocent.cli.lint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.ExitCode;
import eu.ciechanowiec.adocent.cli.Outcome;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import eu.ciechanowiec.adocent.cli.project.ProseProject;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Range typography follows the checking language's active writing policy in linting and rule reports.
 */
class RangeTypographyCommandTest {

    private static final String DOCUMENT = "ranges.adoc";

    private static final String RULE = "LanguageTool.HYPHEN_TO_EN";

    private static final String DASHES = "Markup.NoDashes";

    private static final String PROSE = "The hall seats 120-160 people.";

    private static final int EN_DASH = 0x2013;

    @ParameterizedTest
    @ValueSource(strings = {"", "  LanguageTool.HYPHEN_TO_EN: on\n", "  LanguageTool.category.TYPOGRAPHY: on\n"})
    void plainHyphenPolicyPreventsConflictingRecommendations(String setting, @TempDir Path root) {
        CommandRun run = prepared(root, "rules:\n" + setting + CommandRun.FRAGMENT_RULES);
        run.document(DOCUMENT, "= Synthetic Sample\n\n" + PROSE + "\n\nDelivery takes 3-5 working days.\n");
        assertFalse(identifiers(run).contains(RULE));
        assertTrue(findings(run, RULE).isEmpty());
        assertTrue(findings(run, DASHES).isEmpty());
    }

    @Test
    void disablingPlainHyphensRestoresTheUpstreamRecommendation(@TempDir Path root) {
        CommandRun run = prepared(root, "rules:\n  Markup.NoDashes: off\n" + CommandRun.FRAGMENT_RULES);
        assertTrue(identifiers(run).contains(RULE));
        List<JsonNode> found = findings(run, RULE);
        assertEquals(1, found.size());
        assertEquals(PROSE.indexOf("120-160") + 1, found.getFirst().get("column").asInt());
    }

    @Test
    void languagePolicyOverridesTheSharedSetting(@TempDir Path root) {
        CommandRun run = prepared(
            root, "rules:\n  Markup.NoDashes: off\n" + CommandRun.FRAGMENT_RULES
                + "languages:\n  en:\n    rules:\n      Markup.NoDashes: on\n"
        );
        assertFalse(identifiers(run).contains(RULE));
        assertTrue(findings(run, RULE).isEmpty());
    }

    @Test
    void keepsAnExplicitlyDisabledRangeRuleOffWithoutPlainHyphens(@TempDir Path root) {
        CommandRun run = prepared(
            root, "rules:\n  Markup.NoDashes: off\n  LanguageTool.HYPHEN_TO_EN: off\n"
                + CommandRun.FRAGMENT_RULES
        );
        assertFalse(identifiers(run).contains(RULE));
        assertTrue(findings(run, RULE).isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"on", "off"})
    void preservesQuotedAndLiteralRangesUnderEitherPolicy(String policy, @TempDir Path root) {
        CommandRun run = prepared(root, "rules:\n  Markup.NoDashes: " + policy + "\n" + CommandRun.FRAGMENT_RULES);
        String dashed = PROSE.replace("-", Character.toString(EN_DASH));
        run.document(
            DOCUMENT, "= Synthetic Sample\n\n[quote]\n____\n" + PROSE + "\n\n" + dashed
                + "\n____\n\nThe literal is `120-160 people` or `120" + Character.toString(EN_DASH)
                + "160 people`.\n\n[source,text]\n----\n" + PROSE + "\n" + dashed + "\n----\n"
        );
        assertTrue(findings(run, RULE).isEmpty());
        assertTrue(findings(run, DASHES).isEmpty());
    }

    @Test
    void stillRejectsAnEnDashInAuthoredProse(@TempDir Path root) {
        CommandRun run = prepared(root, "rules:\n" + CommandRun.FRAGMENT_RULES);
        run.document(DOCUMENT, "= Synthetic Sample\n\n" + PROSE.replace("-", Character.toString(EN_DASH)));
        assertEquals(1, findings(run, DASHES).size());
    }

    private static CommandRun prepared(Path root, String configuration) {
        CommandRun run = ProseProject.prepared(root);
        run.configured(configuration);
        run.document(DOCUMENT, "= Synthetic Sample\n\n" + PROSE);
        return run;
    }

    private static List<JsonNode> findings(CommandRun run, String identifier) {
        Outcome outcome = run.perform("lint", DOCUMENT, "--json");
        assertTrue(outcome.diagnostics().isEmpty(), outcome.diagnostics());
        return StreamSupport.stream(LintAnswer.parsed(outcome).spliterator(), false)
            .filter(finding -> identifier.equals(finding.get("rule").asString())).toList();
    }

    private static List<String> identifiers(CommandRun run) {
        Outcome outcome = run.perform("rules", "--json");
        assertEquals(ExitCode.COMPLETED, outcome.code(), outcome.diagnostics());
        return StreamSupport.stream(new ObjectMapper().readTree(outcome.output()).spliterator(), false)
            .map(rule -> rule.get("id").asString()).toList();
    }
}
