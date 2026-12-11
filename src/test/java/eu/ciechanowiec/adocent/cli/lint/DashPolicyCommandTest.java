package eu.ciechanowiec.adocent.cli.lint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.ExitCode;
import eu.ciechanowiec.adocent.cli.Outcome;
import eu.ciechanowiec.adocent.cli.project.ProseProject;
import eu.ciechanowiec.adocent.host.resource.CarriedResource;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Dash compatibility is shared by execution, effective availability and counts in both languages.
 */
class DashPolicyCommandTest {

    private static final String DASHES = "Markup.NoDashes";

    private static final String OFF = "  Markup.NoDashes: off\n";

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    void blocksDefaultRuleCategoryAndLanguageEnablingWhilePlainHyphensAreActive(String language, @TempDir Path root) {
        CommandRun run = prepared(root, language);
        String upstream = upstream(language);
        for (
            String setting : List.of(
                "", "  " + upstream + ": on\n", category(language) + "on\n",
                "languages:\n  " + language + ":\n    rules:\n      " + upstream + ": on\n"
            )
        ) {
            configured(run, setting);
            JsonNode lint = assertLint(run, language);
            List<JsonNode> rules = assertRules(run);
            assertFalse(identifiers(rules).contains(upstream), setting);
            assertEquals(List.of(), findings(lint, upstream));
            assertCount(language, lint, rules);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    void restoresOrdinaryConfigurationAndPreservesSharedEngineState(String language, @TempDir Path root) {
        CommandRun run = prepared(root, language);
        JsonNode initial = assertLint(run, language);
        assertRestoredPolicy(run, language, initial);
        configured(run, OFF + "  " + upstream(language) + ": off\n");
        assertEquals(List.of(), findings(assertLint(run, language), upstream(language)));
        assertFalse(identifiers(assertRules(run)).contains(upstream(language)));
        configured(run, "");
        assertEquals(initial, assertLint(run, language));
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    void appliesLanguageOverridesBeforeCompatibilityAndCategoryOverridesAfterRestoration(
        String language, @TempDir Path root
    ) {
        CommandRun run = prepared(root, language);
        configured(run, OFF + "languages:\n  " + language + ":\n    rules:\n      Markup.NoDashes: on\n");
        List<JsonNode> rules = assertRules(run);
        assertFalse(identifiers(rules).contains(upstream(language)));
        assertEquals(List.of(), findings(assertLint(run, language), upstream(language)));
        configured(run, "languages:\n  " + language + ":\n    rules:\n      Markup.NoDashes: off\n");
        assertEquals(1, findings(assertLint(run, language), upstream(language)).size());
        configured(run, OFF + category(language) + "off\n");
        assertFalse(identifiers(assertRules(run)).contains(upstream(language)));
        assertEquals(List.of(), findings(assertLint(run, language), upstream(language)));
        configured(run, OFF + category(language) + "off\n  " + upstream(language) + ": on\n");
        assertEquals(1, findings(assertLint(run, language), upstream(language)).size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    void reportsAsciiDashesAtTheirSourceAndKeepsThePlainHyphenRepairClear(String language, @TempDir Path root) {
        CommandRun run = prepared(root, language);
        String body = "pl".equals(language) ? prose(language) : "Act of 2000 -- Commercial Companies Code.";
        run.document(document(language), "= Test\n\n" + body + "\n");
        List<JsonNode> found = findings(assertLint(run, language), DASHES);
        assertEquals(1, found.size());
        assertEquals(document(language), found.getFirst().get("path").asString());
        assertEquals(3, found.getFirst().get("line").asInt());
        assertEquals(body.indexOf("--") + 1, found.getFirst().get("column").asInt());
        run.document(document(language), "= Test\n\n" + body.replace("--", "-") + "\n");
        assertEquals(List.of(), findings(assertLint(run, language), DASHES));
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    void retainsQuotedAndLiteralDashesUnderEitherPolicy(String language, @TempDir Path root) {
        CommandRun run = prepared(root, language);
        String body = prose(language);
        run.document(
            document(language), "= Test\n\n[quote]\n____\n" + body + "\n____\n\n`" + body
                + "`\n\n[source,text]\n----\n" + body + "\n----\n"
        );
        for (String setting : List.of("", OFF)) {
            configured(run, setting);
            JsonNode lint = assertLint(run, language);
            assertEquals(List.of(), findings(lint, upstream(language)));
            assertEquals(List.of(), findings(lint, DASHES));
        }
    }

    private static CommandRun prepared(Path root, String language) {
        CommandRun run = ProseProject.prepared(root);
        run.document(document(language), "= Test\n\n" + prose(language) + "\n");
        return run;
    }

    private static String prose(String language) {
        return "pl".equals(language) ? "Ustawa z 15 września 2000 r. -- Kodeks spółek handlowych."
            : "The hall seats 120-160 people.";
    }

    private static String upstream(String language) {
        return "pl".equals(language) ? "LanguageTool.LACZNIK_MYSLNIK" : "LanguageTool.HYPHEN_TO_EN";
    }

    private static String category(String language) {
        return "  LanguageTool.category." + ("pl".equals(language) ? "TYPOGRAPHY" : "PUNCTUATION") + ": ";
    }

    private static String document(String language) {
        return "notes." + language + ".adoc";
    }

    private static void configured(CommandRun run, String settings) {
        run.configured("rules:\n" + CommandRun.FRAGMENT_RULES + settings);
    }

    private static JsonNode assertLint(CommandRun run, String language) {
        Outcome outcome = run.perform("lint", document(language), "--json");
        assertTrue(
            List.of(ExitCode.COMPLETED, ExitCode.ERROR_FINDINGS).contains(outcome.code()), outcome.diagnostics()
        );
        return assertAnswer("lint", outcome);
    }

    private static List<JsonNode> assertRules(CommandRun run) {
        Outcome outcome = run.perform("rules", "--json");
        assertEquals(ExitCode.COMPLETED, outcome.code(), outcome.diagnostics());
        return assertAnswer("rules", outcome).valueStream().toList();
    }

    private static JsonNode assertAnswer(String command, Outcome outcome) {
        JsonNode answer = JsonMapper.shared().readTree(outcome.output());
        String schema = new CarriedResource("/reference/" + command + "-output.schema.json").text();
        assertTrue(
            SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12).getSchema(schema)
                .validate(answer).isEmpty(), outcome.output()
        );
        return answer;
    }

    private static void assertCount(String language, JsonNode lint, List<JsonNode> rules) {
        assertEquals(
            rules.stream().filter(rule -> rule.get("enabled").get(language).asBoolean()).count(),
            lint.get("rules").asLong()
        );
    }

    private static List<String> identifiers(List<JsonNode> rules) {
        return rules.stream().map(rule -> rule.get("id").asString()).toList();
    }

    private static List<JsonNode> findings(JsonNode answer, String rule) {
        return answer.get("findings").valueStream().filter(row -> rule.equals(row.get("rule").asString())).toList();
    }

    private static void assertRestoredPolicy(CommandRun run, String language, JsonNode initial) {
        configured(run, OFF);
        JsonNode restored = assertLint(run, language);
        List<JsonNode> found = findings(restored, upstream(language));
        assertEquals(1, found.size(), restored.toString());
        assertEquals(3, found.getFirst().get("line").asInt());
        String token = "pl".equals(language) ? "--" : "120-160";
        assertEquals(prose(language).indexOf(token) + 1, found.getFirst().get("column").asInt());
        List<JsonNode> rules = assertRules(run);
        assertTrue(identifiers(rules).contains(upstream(language)));
        assertFalse(identifiers(rules).contains(DASHES));
        assertEquals(initial.get("rules"), restored.get("rules"));
        assertCount(language, restored, rules);
    }
}
