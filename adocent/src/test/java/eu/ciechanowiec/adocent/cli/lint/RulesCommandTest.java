package eu.ciechanowiec.adocent.cli.lint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import eu.ciechanowiec.adocent.cli.CommandGrammar;
import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.ExitCode;
import eu.ciechanowiec.adocent.cli.Outcome;
import eu.ciechanowiec.adocent.cli.project.ProseProject;
import eu.ciechanowiec.adocent.host.resource.CarriedResource;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

class RulesCommandTest {

    /*
     * A built-in rule that declares English alone and no setting.
     */
    private static final String IDENTIFIER = "English.Contractions";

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

    private static final String GUIDELINE = "README-guideline-writing.adoc";

    /*
     * A LanguageTool rule the engine documents, so that the reference the registry writes for it is
     * one the engine really names rather than one adocent made up.
     */
    private static final String DOCUMENTED = "LanguageTool.UPPERCASE_SENTENCE_START";

    @Test
    void writesEveryFieldOfABuiltInRule(@TempDir Path workspace) {
        JsonNode rule = written(workspace);
        assertEquals(IDENTIFIER, rule.get("id").asString());
        assertEquals("English", rule.get("group").asString());
        assertEquals("Contractions", rule.get("name").asString());
        assertEquals("builtIn", rule.get("origin").asString());
        assertEquals("error", rule.get("severity").asString());
        assertFalse(rule.get("summary").asString().isBlank());
    }

    @Test
    void writesAnUnavailableValueAsNull(@TempDir Path workspace) {
        assertTrue(named(prepared(workspace), DOCUMENTED).get("rationale").isNull());
    }

    @Test
    void writesTheDeclaredLanguagesOfARuleThatDeclaresBoth(@TempDir Path workspace) {
        assertEquals(List.of(ENGLISH, POLISH), languages(prepared(workspace), INDEX));
    }

    @Test
    void writesTheEnabledStateOfBothLanguages(@TempDir Path workspace) {
        JsonNode enabled = named(prepared(workspace), INDEX).get("enabled");
        assertTrue(enabled.get(ENGLISH).asBoolean());
        assertTrue(enabled.get(POLISH).asBoolean());
    }

    @Test
    void writesTheApplicabilityOfBothLanguages(@TempDir Path workspace) {
        JsonNode applicable = written(workspace).get("applicable");
        assertTrue(applicable.get(ENGLISH).asBoolean());
        assertFalse(applicable.get(POLISH).asBoolean());
    }

    @Test
    void writesNoSettingForARuleThatDeclaresNone(@TempDir Path workspace) {
        JsonNode rule = written(workspace);
        assertTrue(rule.get("defaultSettings").isEmpty());
        assertTrue(rule.get("effectiveSettings").get(ENGLISH).isEmpty());
        assertTrue(rule.get("effectiveSettings").get(POLISH).isEmpty());
    }

    @Test
    void writesTheEffectiveSettingsOfARuleAvailableOnlyInPolish(@TempDir Path workspace) {
        CommandRun run = prepared(workspace);
        run.configured("languages:%n  en:%n    rules:%n      %s: off%n".formatted(INDEX));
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
        JsonNode rules = new ObjectMapper().readTree(listed(prepared(workspace)).output());
        List<String> identifiers = StreamSupport.stream(rules.spliterator(), false)
            .map(rule -> rule.get("id").asString())
            .toList();
        assertEquals(identifiers.stream().sorted().toList(), identifiers);
    }

    @Test
    void writesOnlyOneLanguageForARuleThatDeclaresOne(@TempDir Path workspace) {
        assertEquals(List.of(ENGLISH), languages(prepared(workspace), IDENTIFIER));
    }

    /*
     * Comparing controlled files guards document reading against an altered guideline. This command
     * reads no document, so guideline changes cannot affect its answer. Configuration is still
     * validated against the schema the JAR carries.
     */
    @Test
    void writesTheRegistryOverADriftedControlledFile(@TempDir Path workspace) {
        CommandRun run = prepared(workspace);
        run.file(GUIDELINE);
        assertEquals(IDENTIFIER, named(run, IDENTIFIER).get("id").asString());
    }

    @Test
    void leavesTheDocumentExpansionSettingOutOfEitherRuleAndValidatesTheRealAnswer(@TempDir Path workspace) {
        CommandRun run = prepared(workspace);
        run.configured(
            """
                document:
                  expandInEachSection: false
                languages:
                  pl:
                    document:
                      expandInEachSection: true
                """
        );
        Outcome outcome = listed(run);
        assertEquals(ExitCode.COMPLETED, outcome.code());
        JsonNode rules = new ObjectMapper().readTree(outcome.output());
        assertEquals(
            List.of(), SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
                .getSchema(new CarriedResource("/reference/rules-output.schema.json").text()).validate(rules)
        );
        for (String identifier : List.of("Terminology.Acronyms", "Polish.ActAbbreviation")) {
            JsonNode rule = named(run, identifier);
            assertFalse(rule.has("defaultSettings") && rule.get("defaultSettings").has("expandInEachSection"));
            assertTrue(
                rule.get("effectiveSettings").valueStream().noneMatch(settings -> settings.has("expandInEachSection"))
            );
        }
    }

    /*
     * Reading the registry is performed by the process the person started, and a person watching it
     * is shown what it waits on. The line is taken back before the listing is written.
     */
    @Test
    void drawsWhatTheRunIsDoingAndTakesItBackBeforeTheListing(@TempDir Path workspace) {
        Outcome outcome = prepared(workspace).performWatched("rules");
        assertEquals(ExitCode.COMPLETED, outcome.code(), outcome.diagnostics());
        assertTrue(outcome.diagnostics().contains("Reading the effective registry"), outcome.diagnostics());
        assertTrue(outcome.diagnostics().endsWith("\r\033[2K"), outcome.diagnostics());
        assertTrue(outcome.output().contains(IDENTIFIER), outcome.output());
    }

    private static List<String> languages(CommandRun run, String identifier) {
        return StreamSupport.stream(named(run, identifier).get("languages").spliterator(), false)
            .map(JsonNode::asString)
            .toList();
    }

    private static CommandRun prepared(Path workspace) {
        return ProseProject.prepared(workspace);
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
        return StreamSupport.stream(new ObjectMapper().readTree(outcome.output()).spliterator(), false)
            .filter(rule -> identifier.equals(rule.get("id").asString()))
            .findFirst()
            .orElseThrow();
    }
}
