package eu.ciechanowiec.adocent.cli.wording;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.ExitCode;
import eu.ciechanowiec.adocent.cli.Outcome;
import eu.ciechanowiec.adocent.cli.project.ProseProject;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.resource.CarriedResource;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class LegalLatinCommandTest {

    private static final int EXPRESSIONS_LINE = 12;

    private static final String RULE = "Polish.LegalLatin";

    @ParameterizedTest
    @EnumSource(Language.class)
    void checksThePolishLanguageReadingWithoutLeakingIntoEnglish(Language language, @TempDir Path root) {
        CommandRun run = ProseProject.prepared(root);
        String document = "notes." + language.label() + ".adoc";
        String body = """
            = Dokument

            Sąd stosuje a contrario.

            [.lang-la]
            Sąd stosuje a contrario.

            [.lang-en]
            The court uses a contrario and squeeze-out.

            [.lang-pl]
            Sąd stosuje [.lang-la]#a contrario# i [.lang-en]#squeeze-out#.
            """;
        run.document(document, body);
        JsonNode answer = assertSchema(run.perform("lint", document, "--json"), "lint-output");
        List<JsonNode> found = matching(answer);
        assertEquals(language == Language.POLISH ? 4 : 2, found.size(), found.toString());
        assertEquals(
            language == Language.POLISH ? List.of(3, 6, EXPRESSIONS_LINE, EXPRESSIONS_LINE) : List.of(
                EXPRESSIONS_LINE, EXPRESSIONS_LINE
            ), lines(found)
        );
        assertTrue(found.stream().allMatch(finding -> "error".equals(finding.get("severity").asString())));
        JsonNode rules = assertSchema(run.perform("rules", "--json"), "rules-output");
        JsonNode rule = rules.valueStream().filter(item -> RULE.equals(item.get("id").asString()))
            .findFirst().orElseThrow();
        assertTrue(rule.get("applicable").get("pl").asBoolean());
        assertFalse(rule.get("applicable").get("en").asBoolean());
    }

    @Test
    void retainsWholeLatinBlocksWithNativeOwnersAndOrdinaryNotes(@TempDir Path root) {
        CommandRun run = ProseProject.prepared(root);
        run.document(
            "notes.pl.adoc", """
                = Dokument

                [.lang-la]
                --
                Sąd stosuje _a contrario_.

                * Skutek ex tunc.
                * Skutek ab initio.

                Uwaga.footnote:[Skutek de minimis.]
                --

                [.lang-en]
                The effect is ex tunc.
                """
        );
        List<JsonNode> found = matching(assertSchema(run.perform("lint", "notes.pl.adoc", "--json"), "lint-output"));
        assertEquals(List.of(5, 7, 8, 10), lines(found), found.toString());
    }

    @Test
    void honorsExactProjectNamesAndRuleSelection(@TempDir Path root) {
        CommandRun run = ProseProject.prepared(root);
        run.document(".adocent/vocabulary.txt", "pomoc de minimis\nsqueeze-out\n");
        run.document("notes.pl.adoc", "= Dokument\n\nOtrzymano pomoc de minimis. Skutek de minimis i squeeze-out.\n");
        Outcome outcome = run.perform("lint", "notes.pl.adoc", "--json");
        assertEquals(ExitCode.ERROR_FINDINGS, outcome.code());
        assertEquals(2, matching(assertSchema(outcome, "lint-output")).size());
        run.configured("rules:\n  Polish.LegalLatin: off\n" + CommandRun.FRAGMENT_RULES);
        assertEquals(List.of(), matching(assertSchema(run.perform("lint", "notes.pl.adoc", "--json"), "lint-output")));
    }

    private static List<Integer> lines(List<JsonNode> found) {
        return found.stream().map(finding -> finding.get("line").asInt()).toList();
    }

    private static List<JsonNode> matching(JsonNode answer) {
        return answer.get("findings").valueStream().filter(finding -> RULE.equals(finding.get("rule").asString()))
            .toList();
    }

    private static JsonNode assertSchema(Outcome outcome, String schema) {
        JsonNode answer = JsonMapper.shared().readTree(outcome.output());
        assertEquals(
            List.of(), SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
                .getSchema(new CarriedResource("/reference/" + schema + ".schema.json").text()).validate(answer)
        );
        return answer;
    }
}
