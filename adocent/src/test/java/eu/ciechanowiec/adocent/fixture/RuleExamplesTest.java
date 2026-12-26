package eu.ciechanowiec.adocent.fixture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Native minimal pairs and counterexamples run through the ordinary finding and suppression pipeline.
 */
class RuleExamplesTest {

    private static final Path EXAMPLES = Path.of("src/test/resources/parity/rule-examples.json");

    private static final String VOCABULARY = "Vocabulary";

    @ParameterizedTest
    @MethodSource("examples")
    @SneakyThrows
    void findsExactlyTheIndependentlyMarkedDefects(
        JsonNode example, Language language, boolean included, @TempDir Path root
    ) {
        MarkedExample marked = new MarkedExample(
            "= Example\n\n" + example.required(language.label()).asString() + "\n"
        );
        String name = "example." + language.label() + ".adoc";
        Path fixture = root.resolve(name);
        Files.writeString(fixture, marked.source());
        if (example.has(language.label() + VOCABULARY)) {
            Files.writeString(
                root.resolve("example." + language.label() + ".vocabulary.txt"),
                example.required(language.label() + VOCABULARY).asString()
            );
        }
        RuleId rule = rule(example, language);
        Path workspace = Files.createTempDirectory(root, "workspace");
        JsonNode actual = JsonMapper.shared().readTree(new FixtureRun(workspace, included).findings(fixture, rule));
        List<List<Integer>> positions = StreamSupport.stream(actual.spliterator(), false)
            .map(finding -> List.of(finding.required("line").asInt(), finding.required("column").asInt())).toList();
        assertEquals(marked.positions(), positions, example + "; included=" + included);
        assertTrue(actual.valueStream().allMatch(finding -> name.equals(finding.required("path").asString())));
        assertFalse(example.required("scenario").asString().isBlank());
    }

    @Test
    void everyScenarioCarriesBothNativeExamples() {
        List<JsonNode> written = written();
        assertFalse(written.isEmpty());
        written.forEach(
            example -> {
                assertFalse(example.required("en").asString().isBlank());
                assertFalse(example.required("pl").asString().isBlank());
            }
        );
    }

    @Test
    @SneakyThrows
    void retainsEveryIndependentlyRequiredConceptAndScenario() {
        Path inventory = EXAMPLES.resolveSibling("required-scenarios.json");
        List<String> required = JsonMapper.shared().readTree(Files.readString(inventory))
            .valueStream().map(JsonNode::asString).toList();
        List<String> actual = written().stream().map(RuleExamplesTest::identity).toList();
        assertEquals(Set.copyOf(required), Set.copyOf(actual));
        assertEquals(required.size(), actual.size());
        assertEquals(actual.size(), Set.copyOf(actual).size());
    }

    private static String identity(JsonNode example) {
        String concept = example.has("rule") ? example.required("rule").asString()
            : example.required("enRule").asString() + "|" + example.required("plRule").asString();
        return concept + "/" + example.required("scenario").asString();
    }

    private static Stream<Arguments> examples() {
        return written().stream().flatMap(
            example -> Arrays.stream(Language.values()).flatMap(
                language -> Stream.of(false, true).map(included -> Arguments.of(example, language, included))
            )
        );
    }

    @SneakyThrows
    private static List<JsonNode> written() {
        JsonNode root = JsonMapper.shared().readTree(Files.readString(EXAMPLES));
        return StreamSupport.stream(root.spliterator(), false).toList();
    }

    private static RuleId rule(JsonNode example, Language language) {
        String identity = example.required(example.has("rule") ? "rule" : language.label() + "Rule").asString();
        int separator = identity.indexOf('.');
        return RuleId.of(identity.substring(0, separator), identity.substring(separator + 1));
    }
}
