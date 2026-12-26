package eu.ciechanowiec.adocent.cli.lint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.ExitCode;
import eu.ciechanowiec.adocent.cli.Outcome;
import eu.ciechanowiec.adocent.cli.project.ProseProject;
import eu.ciechanowiec.adocent.registry.RuleCatalog;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

class RuleCountsCommandTest {

    private static final String RULES = "rules";

    private static final String LINT = "lint";

    private static final String ENABLED = "enabled";

    private static final String JSON = "--json";

    private static final String INDEX = "Readability.Index";

    private static final String ARTICLE = "LanguageTool.EN_A_VS_AN";

    private static final String ARROWS = "LanguageTool.ARROWS";

    private static final String OVERRIDDEN = """
        rules:
          LanguageTool.category.MISC: off
          LanguageTool.EN_A_VS_AN: on
          Readability.Index: off
        languages:
          pl:
            rules:
              Readability.Index: on
        """;

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    void countsTheListedLanguageRulesEvenWhenTheyFindNothing(String language, @TempDir Path workspace) {
        CommandRun run = ProseProject.prepared(workspace);
        String document = "notes.%s.adoc".formatted(language);
        run.document(document, "");
        JsonNode lint = answer(run.perform(LINT, document, JSON));
        List<JsonNode> listed = listed(run);
        long selected = listed.stream().filter(rule -> rule.get(ENABLED).get(language).asBoolean()).count();
        assertEquals(selected, lint.get(RULES).asLong());
        assertTrue(selected > new RuleCatalog().rules().size());
        assertEquals(0, lint.get("findings").size());
        assertEquals(listed.size(), listed.stream().map(rule -> rule.get("id").asString()).distinct().count());
    }

    @Test
    void omitsDisabledBuiltInAndLanguageToolRules(@TempDir Path workspace) {
        CommandRun run = ProseProject.prepared(workspace);
        run.configured("rules:%n  %s: off%n  %s: off%n".formatted(INDEX, ARTICLE));
        List<String> identifiers = identifiers(run);
        assertFalse(identifiers.contains(INDEX));
        assertFalse(identifiers.contains(ARTICLE));
    }

    @Test
    void retainsOnlyTheLanguageThatEnablesASharedRule(@TempDir Path workspace) {
        CommandRun run = ProseProject.prepared(workspace);
        run.configured("rules:%n  %s: off%nlanguages:%n  pl:%n    rules:%n      %s: on%n".formatted(INDEX, INDEX));
        JsonNode index = listed(run).stream().filter(rule -> INDEX.equals(rule.get("id").asString()))
            .findFirst().orElseThrow();
        assertFalse(index.get(ENABLED).get("en").asBoolean());
        assertTrue(index.get(ENABLED).get("pl").asBoolean());
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    void keepsCountsConsistentUnderCategoryAndLanguageOverrides(String language, @TempDir Path workspace) {
        CommandRun run = ProseProject.prepared(workspace);
        run.configured(OVERRIDDEN.replaceFirst("rules:\n", "rules:\n" + CommandRun.FRAGMENT_RULES));
        String document = "notes.%s.adoc".formatted(language);
        run.document(document, "");
        long available = listed(run).stream().filter(rule -> rule.get(ENABLED).get(language).asBoolean()).count();
        assertEquals(available, answer(run.perform(LINT, document, JSON)).get(RULES).asLong());
    }

    @ParameterizedTest
    @ValueSource(strings = {"DATE_FUTURE_VERB_PAST", "REP_PASSIVE_VOICE", "EN_COMPOUNDS"})
    void keepsUnreachableRulesAbsentEvenWhenExplicitlyEnabled(String identifier, @TempDir Path workspace) {
        CommandRun run = ProseProject.prepared(workspace);
        String named = "LanguageTool." + identifier;
        run.configured("rules:%n  %s: on%n".formatted(named));
        assertFalse(identifiers(run).contains(named));
    }

    @Test
    void countsOneIdentityWhenSeveralPatternsBecomeAvailable(@TempDir Path workspace) {
        CommandRun run = ProseProject.prepared(workspace);
        run.document("notes.adoc", "");
        int before = answer(run.perform(LINT, "notes.adoc", JSON)).get(RULES).asInt();
        assertFalse(identifiers(run).contains(ARROWS));
        run.configured("rules:%n  %s: on%n%s".formatted(ARROWS, CommandRun.FRAGMENT_RULES));
        JsonNode after = answer(run.perform(LINT, "notes.adoc", JSON));
        assertEquals(before + 1, after.get(RULES).asInt());
        assertEquals(1, identifiers(run).stream().filter(ARROWS::equals).count());
        assertEquals(0, after.get("findings").size());
    }

    @Test
    void letsAnExplicitRuleOverrideItsDisabledCategory(@TempDir Path workspace) {
        CommandRun run = ProseProject.prepared(workspace);
        run.configured("rules:\n  LanguageTool.category.MISC: off\n");
        assertFalse(identifiers(run).contains(ARTICLE));
        run.configured("rules:%n  LanguageTool.category.MISC: off%n  %s: on%n".formatted(ARTICLE));
        assertTrue(identifiers(run).contains(ARTICLE));
    }

    @Test
    void reportsZeroWhenTheProjectDisablesEveryAvailableIdentity(@TempDir Path workspace) {
        CommandRun run = ProseProject.prepared(workspace);
        String disabled = identifiers(run).stream().map("  %s: off%n"::formatted)
            .collect(Collectors.joining());
        // Disabling NoDashes restores the otherwise hidden dash recommendations.
        run.configured(
            "rules:\n" + CommandRun.FRAGMENT_RULES + disabled
                + "  LanguageTool.HYPHEN_TO_EN: off\n  LanguageTool.LACZNIK_MYSLNIK: off\n"
        );
        run.document("notes.adoc", "");
        assertEquals(List.of(), listed(run));
        assertEquals(0, answer(run.perform(LINT, "notes.adoc", JSON)).get(RULES).asInt());
        assertTrue(run.perform(RULES).output().contains("0 rules available · English: 0 rules · Polish: 0 rules"));
    }

    @Test
    void countsTheUnionOfDocumentRulesAndMarkedTextRules(@TempDir Path workspace) {
        CommandRun run = ProseProject.prepared(workspace);
        List<JsonNode> available = listed(run);
        Set<String> textGroups = Set.of(
            "Prose", "Terminology", "Convention", "Readability", "English", "Polish", "LanguageTool"
        );
        Set<String> expected = Stream.concat(
            available.stream().filter(rule -> rule.get(ENABLED).get("pl").asBoolean()),
            available.stream().filter(rule -> rule.get(ENABLED).get("en").asBoolean())
                .filter(rule -> textGroups.contains(rule.get("id").asString().split("\\.", -1)[0]))
        ).map(rule -> rule.get("id").asString()).collect(Collectors.toSet());
        String paragraph = "[.lang-en]\n====\nThe cat sleeps.\n====\n";
        run.document("notes.pl.adoc", "= Test\n\n" + paragraph);
        JsonNode first = answer(run.perform(LINT, "notes.pl.adoc", JSON));
        assertEquals("pl", first.get("language").asString());
        assertEquals(expected.size(), first.get(RULES).asInt());
        assertEquals(3, first.get("words").asInt());
        assertEquals(1, first.get("sentences").asInt());
        run.document("notes.pl.adoc", "= Test\n\n" + paragraph + "\n" + paragraph);
        JsonNode repeated = answer(run.perform(LINT, "notes.pl.adoc", JSON));
        assertEquals(first.get(RULES), repeated.get(RULES));
        assertEquals(6, repeated.get("words").asInt());
        assertEquals(2, repeated.get("sentences").asInt());
    }

    @Test
    void keepsInlineLanguageSpansOutsideTheAdditionalRuleCount(@TempDir Path workspace) {
        CommandRun run = ProseProject.prepared(workspace);
        long expected = listed(run).stream().filter(rule -> rule.get(ENABLED).get("pl").asBoolean()).count();
        run.document("notes.pl.adoc", "= Test\n\nZakładka nazywa się [.lang-en]#Payment Dates#.\n");
        assertEquals(expected, answer(run.perform(LINT, "notes.pl.adoc", JSON)).get(RULES).asLong());
    }

    private static List<String> identifiers(CommandRun run) {
        return listed(run).stream().map(rule -> rule.get("id").asString()).toList();
    }

    private static List<JsonNode> listed(CommandRun run) {
        return StreamSupport.stream(answer(run.perform(RULES, JSON)).spliterator(), false).toList();
    }

    private static JsonNode answer(Outcome outcome) {
        assertEquals(ExitCode.COMPLETED, outcome.code(), outcome.diagnostics() + outcome.output());
        return new ObjectMapper().readTree(outcome.output());
    }
}
