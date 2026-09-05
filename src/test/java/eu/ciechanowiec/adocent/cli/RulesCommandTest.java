package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;

class RulesCommandTest {

    private static final String RULE = "PartyNaming";

    private static final String IDENTIFIER = "Project.PartyNaming";

    private static final String ENGLISH = "en";

    private static final String POLISH = "pl";

    private static final String INDEX = "Readability.Index";

    /*
     * A built-in rule that carries every piece of prose the catalog states. Every built-in rule now
     * does, so any of them would serve, and this one is named because it was the last to be written.
     */
    private static final String STATED = "English.AmericanSpelling";

    /*
     * The sentence lengths the catalog declares for Readability.Index, which differ by language.
     */
    private static final int ENGLISH_MAX = 45;

    private static final int POLISH_MAX = 65;

    private static final String SCHEMA = ".adocent/adocent.schema.json";

    /*
     * A LanguageTool rule the engine documents, so that the reference the registry writes for it is
     * one the engine really names rather than one adocent made up.
     */
    private static final String DOCUMENTED = "LanguageTool.UPPERCASE_SENTENCE_START";

    @Test
    void writesEveryFieldOfACustomRule(@TempDir Path workspace) {
        JsonNode rule = written(workspace);
        assertEquals(IDENTIFIER, rule.get("id").asString());
        assertEquals("Project", rule.get("group").asString());
        assertEquals(RULE, rule.get("name").asString());
        assertEquals("project", rule.get("origin").asString());
        assertEquals("error", rule.get("severity").asString());
        assertEquals("Flags a word.", rule.get("summary").asString());
        assertEquals("The word is wrong.", rule.get("rationale").asString());
        assertEquals("the word", rule.get("failingExample").asString());
    }

    @Test
    void writesAnUnavailableValueAsNull(@TempDir Path workspace) {
        assertTrue(written(workspace).get("reference").isNull());
    }

    @Test
    void writesTheDeclaredLanguagesOfACustomRule(@TempDir Path workspace) {
        assertEquals(List.of(ENGLISH, POLISH), languages(prepared(workspace)));
    }

    @Test
    void writesTheEnabledStateOfBothLanguages(@TempDir Path workspace) {
        JsonNode enabled = written(workspace).get("enabled");
        assertTrue(enabled.get(ENGLISH).asBoolean());
        assertTrue(enabled.get(POLISH).asBoolean());
    }

    @Test
    void writesTheApplicabilityOfBothLanguages(@TempDir Path workspace) {
        JsonNode applicable = written(workspace).get("applicable");
        assertTrue(applicable.get(ENGLISH).asBoolean());
        assertTrue(applicable.get(POLISH).asBoolean());
    }

    @Test
    void writesNoSettingForACustomRule(@TempDir Path workspace) {
        JsonNode rule = written(workspace);
        assertTrue(rule.get("defaultSettings").isEmpty());
        assertTrue(rule.get("effectiveSettings").get(ENGLISH).isEmpty());
        assertTrue(rule.get("effectiveSettings").get(POLISH).isEmpty());
    }

    @Test
    void writesTheEffectiveSettingsOfARuleThatIsTurnedOff(@TempDir Path workspace) {
        CommandRun run = prepared(workspace);
        run.configured("rules:%n  %s: off%n".formatted(INDEX));
        JsonNode rule = named(run, INDEX);
        assertFalse(rule.get("enabled").get(ENGLISH).asBoolean());
        assertEquals(ENGLISH_MAX, rule.get("effectiveSettings").get(ENGLISH).get("max").asInt());
    }

    @Test
    void writesTheDeclaredSettingOfABuiltInRuleForBothLanguages(@TempDir Path workspace) {
        JsonNode declared = named(prepared(workspace), INDEX)
            .get("defaultSettings")
            .get("max");
        assertEquals(ENGLISH_MAX, declared.get(ENGLISH).asInt());
        assertEquals(POLISH_MAX, declared.get(POLISH).asInt());
    }

    @Test
    void writesEveryPieceOfProseOfABuiltInRule(@TempDir Path workspace) {
        JsonNode rule = named(prepared(workspace), STATED);
        assertEquals("builtIn", rule.get("origin").asString());
        assertFalse(rule.get("rationale").asString().isBlank());
        assertFalse(rule.get("reference").asString().isBlank());
        assertFalse(rule.get("failingExample").asString().isBlank());
    }

    @Test
    void writesTheUpstreamReferenceOfALanguageToolRule(@TempDir Path workspace) {
        JsonNode rule = named(prepared(workspace), DOCUMENTED);
        assertEquals("languageTool", rule.get("origin").asString());
        assertFalse(rule.get("reference").asString().isBlank());
    }

    @Test
    void writesTheRulesOrderedByRuleId(@TempDir Path workspace) {
        JsonNode rules = LintCommandTest.parsed(listed(prepared(workspace)));
        List<String> identifiers = StreamSupport.stream(rules.spliterator(), false)
            .map(rule -> rule.get("id").asString())
            .toList();
        assertEquals(identifiers.stream().sorted().toList(), identifiers);
    }

    @Test
    void writesOnlyOneLanguageForARuleThatDeclaresOne(@TempDir Path workspace) {
        CommandRun run = LintCommandTest.prepared(workspace);
        run.rule(RULE, RuleSource.englishOnly(RULE, "client").text());
        assertEquals(List.of(ENGLISH), languages(run));
    }

    /*
     * The comparison of the controlled files guards the reading of a document against a guideline or a
     * schema adocent did not write, and this command reads no document. The schema the configuration is
     * held to is the one the JAR carries, so a drifted copy on disk cannot reach the registry, and a
     * command the specification defines no failure for goes on answering.
     */
    @Test
    void writesTheRegistryOverADriftedControlledFile(@TempDir Path workspace) {
        CommandRun run = prepared(workspace);
        run.file(SCHEMA);
        assertEquals(IDENTIFIER, named(run, IDENTIFIER).get("id").asString());
    }

    private static List<String> languages(CommandRun run) {
        return StreamSupport.stream(named(run, IDENTIFIER).get("languages").spliterator(), false)
            .map(JsonNode::asString)
            .toList();
    }

    private static CommandRun prepared(Path workspace) {
        CommandRun run = LintCommandTest.prepared(workspace);
        run.rule(RULE, RuleSource.flagging(RULE, "client").text());
        return run;
    }

    /*
     * A test reading the registry asks for the machine answer rather than the listing, for the reason
     * a test reading a lint run does.
     */
    private static Outcome listed(CommandRun run) {
        return run.perform("rules", CommandGrammar.JSON_OPTION);
    }

    private static JsonNode written(Path workspace) {
        return named(prepared(workspace), IDENTIFIER);
    }

    private static JsonNode named(CommandRun run, String identifier) {
        Outcome outcome = listed(run);
        assertEquals(ExitCode.COMPLETED, outcome.code());
        return StreamSupport.stream(LintCommandTest.parsed(outcome).spliterator(), false)
            .filter(rule -> identifier.equals(rule.get("id").asString()))
            .findFirst()
            .orElseThrow();
    }
}
