package eu.ciechanowiec.adocent.cli.lint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.ExitCode;
import eu.ciechanowiec.adocent.cli.Outcome;
import eu.ciechanowiec.adocent.cli.project.ProseProject;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Optional Polish rhyme feedback remains explicitly selectable without changing other checks.
 */
class RhymePolicyCommandTest {

    private static final String RULE = "LanguageTool.RYMY";

    private static final String DOCUMENT = "notes.pl.adoc";

    private static final String ON = "  LanguageTool.RYMY: on\n";

    private static final String SAMPLE = "Na sali stali delegaci.";

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Na sali stali delegaci.|sali stali",
            "Nad brzegiem śpiewa mewa.|śpiewa mewa",
            "Brakuje pewności zgodności.|pewności zgodności"
        }
    )
    void skipsRhymesByDefaultAndRestoresThemOnRequest(String prose, String pair, @TempDir Path root) {
        CommandRun run = prepared(root, prose);
        JsonNode before = assertLint(run, DOCUMENT);
        assertEquals(List.of(), rhymes(before));
        configured(run, ON);
        JsonNode enabled = assertLint(run, DOCUMENT);
        List<JsonNode> findings = rhymes(enabled);
        assertFalse(findings.isEmpty(), enabled.toString());
        assertEquals(nonRhymes(before), nonRhymes(enabled));
        assertTrue(findings.stream().allMatch(row -> row.required("column").asInt() == prose.indexOf(pair) + 1));
        assertTrue(findings.stream().allMatch(row -> row.required("line").asInt() == 3));
        assertTrue(findings.stream().allMatch(row -> DOCUMENT.equals(row.required("path").asString())));
        configured(run, "");
        assertEquals(before, assertLint(run, DOCUMENT));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Lampa świeci nad stołem.", "Czujnik zmierzył wilgotność.", "Zapisano wynik pomiaru."})
    void keepsNonRhymingProseClearUnderEitherState(String prose, @TempDir Path root) {
        CommandRun run = prepared(root, prose);
        assertEquals(List.of(), rhymes(assertLint(run, DOCUMENT)));
        configured(run, ON);
        assertEquals(List.of(), rhymes(assertLint(run, DOCUMENT)));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        ignoreLeadingAndTrailingWhitespace = false,
        value = {
            "languages:\\n  pl:\\n    rules:\\n      LanguageTool.RYMY: on\\n|true",
            "  LanguageTool.category.MISC: on\\n|true",
            "  LanguageTool.category.MISC: on\\n  LanguageTool.RYMY: off\\n|false",
            "  LanguageTool.RYMY: on\\nlanguages:\\n  pl:\\n    rules:\\n      LanguageTool.RYMY: off\\n|false"
        }
    )
    void honorsLanguageAndCategoryOverrides(String settings, boolean enabled, @TempDir Path root) {
        CommandRun run = prepared(root, SAMPLE);
        configured(run, settings.replace("\\n", "\n"));
        assertEquals(enabled, !rhymes(assertLint(run, DOCUMENT)).isEmpty());
    }

    @Test
    void listsOnePolishRuleAndCountsItOnlyWhenEnabled(@TempDir Path root) {
        CommandRun run = prepared(root, "");
        int before = assertLint(run, DOCUMENT).required("rules").asInt();
        assertTrue(assertRules(run).stream().noneMatch(row -> RULE.equals(row.required("id").asString())));
        configured(run, ON);
        assertEquals(before + 1, assertLint(run, DOCUMENT).required("rules").asInt());
        List<JsonNode> rows = assertRules(run).stream()
            .filter(row -> RULE.equals(row.required("id").asString())).toList();
        assertEquals(1, rows.size());
        assertTrue(rows.getFirst().required("enabled").required("pl").asBoolean());
        assertFalse(rows.getFirst().required("enabled").required("en").asBoolean());
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    void preservesIndependentErrorsInBothLanguages(String language, @TempDir Path root) {
        CommandRun run = ProseProject.prepared(root);
        String document = "notes." + language + ".adoc";
        String prose = "pl".equals(language) ? "Brama jest jest otwarta." : "The gate is is open.";
        run.document(document, "= Test\n\n" + prose + "\n");
        JsonNode before = assertLint(run, document);
        assertTrue(
            before.required("findings").valueStream()
                .anyMatch(row -> "Prose.Repetition".equals(row.required("rule").asString()))
        );
        configured(run, "languages:\n  pl:\n    rules:\n      LanguageTool.RYMY: on\n");
        assertEquals(before.required("findings"), assertLint(run, document).required("findings"));
    }

    private static CommandRun prepared(Path root, String prose) {
        CommandRun run = ProseProject.prepared(root);
        run.document(DOCUMENT, "= Próba\n\n" + prose + "\n");
        return run;
    }

    private static void configured(CommandRun run, String settings) {
        run.configured("rules:\n" + CommandRun.FRAGMENT_RULES + settings);
    }

    private static JsonNode assertLint(CommandRun run, String document) {
        Outcome outcome = run.perform("lint", document, "--json");
        assertTrue(
            List.of(ExitCode.COMPLETED, ExitCode.ERROR_FINDINGS).contains(outcome.code()), outcome.diagnostics()
        );
        return JsonMapper.shared().readTree(outcome.output());
    }

    private static List<JsonNode> assertRules(CommandRun run) {
        Outcome outcome = run.perform("rules", "--json");
        assertEquals(ExitCode.COMPLETED, outcome.code(), outcome.diagnostics());
        return JsonMapper.shared().readTree(outcome.output()).valueStream().toList();
    }

    private static List<JsonNode> rhymes(JsonNode answer) {
        return answer.required("findings").valueStream()
            .filter(row -> RULE.equals(row.required("rule").asString())).toList();
    }

    private static List<JsonNode> nonRhymes(JsonNode answer) {
        return answer.required("findings").valueStream()
            .filter(row -> !RULE.equals(row.required("rule").asString())).toList();
    }
}
