package eu.ciechanowiec.adocent.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.CarriedResource;
import eu.ciechanowiec.adocent.host.JarVersion;
import eu.ciechanowiec.adocent.languagetool.LanguageToolCategories;
import eu.ciechanowiec.adocent.registry.BuiltInRule;
import eu.ciechanowiec.adocent.registry.EffectiveRegistry;
import eu.ciechanowiec.adocent.registry.RuleCatalog;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * The manual includes the runtime contracts and supplies configuration additions that they accept.
 */
class SpecificationConformanceTest {

    private static final Pattern YAML_BLOCK = Pattern.compile("(?ms)^\\[source,yaml]\\R----\\R(.*?)^----$");

    @Test
    void holdsTheSameRuleIdentifiersInTheSchemaAndTheRegistry() {
        Set<String> schema = new ConfigurationSchema().builtInRuleIds();
        Set<String> registry = new EffectiveRegistry(new RuleCatalog()).rules().stream()
            .map(rule -> rule.id().toString()).collect(Collectors.toSet());
        assertEquals(schema, registry);
    }

    @Test
    void declaresTheSameSettingNamesAndTypesInTheCatalogAndSchema() {
        JsonNode definitions = JsonMapper.shared().readTree(
            new CarriedResource("/reference/adocent.schema.json").text()
        ).get("$defs");
        JsonNode mapping = definitions.get("ruleMapping").get("properties");
        new RuleCatalog().rules().forEach(rule -> assertSetting(definitions, mapping, rule));
    }

    private static void assertSetting(JsonNode definitions, JsonNode mapping, BuiltInRule rule) {
        rule.setting().ifPresent(
            setting -> {
                String reference = mapping.get(rule.id().toString()).get("$ref").asString();
                JsonNode entry = definitions.get(reference.substring(reference.lastIndexOf('/') + 1));
                JsonNode property = entry.get("anyOf").get(1).get("properties").get(setting.name());
                JsonNode type = property.has("$ref") ? definitions.get("positiveInteger") : property;
                assertEquals(setting.type(), type.get("type").asString(), rule.id().toString());
            }
        );
    }

    @ParameterizedTest
    @MethodSource("configurationExamples")
    void acceptsEveryConfigurationAdditionShownInTheManual(String example) {
        JsonNode initialized = new YamlText(
            new CarriedResource("/initialization/.adocent/adocent.yaml").text()
        ).parsed();
        ObjectNode configuration = (ObjectNode) initialized;
        configuration.setAll((ObjectNode) new YamlText(example).parsed());
        assertDoesNotThrow(() -> new ConfigurationSchema().validated(configuration), example);
    }

    @SneakyThrows
    private static Stream<String> configurationExamples() {
        return YAML_BLOCK.matcher(Files.readString(Path.of("README.adoc"))).results()
            .map(found -> found.group(1));
    }

    @Test
    @SneakyThrows
    void declaresTheVersionOfThisBuildInTheConfigurationFileOfThisRepository() {
        String written = Files.readString(Path.of(".adocent", "adocent.yaml"));
        assertDoesNotThrow(() -> new ConfiguredVersion(new YamlText(written).parsed()).validated());
        assertEquals("version: " + new JarVersion().reported(), written.lines().findFirst().orElseThrow());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"adocent.schema.json", "built-in-rules.json", "wording.json", "wording.schema.json",
            "language-parity.json"}
    )
    @SneakyThrows
    void includesTheSameReferencesTheRuntimeCarries(String name) {
        String manual = Files.readString(Path.of("README.adoc"));
        String source = "src/main/resources/reference/" + name;
        assertTrue(manual.contains("include::" + source + "[]"), name);
        assertEquals(Files.readString(Path.of(source)), new CarriedResource("/reference/" + name).text());
    }

    @Test
    @SneakyThrows
    void resolvesEveryBuiltInRuleGuidanceReference() {
        JsonNode rules = JsonMapper.shared().readTree(new CarriedResource("/reference/built-in-rules.json").text());
        for (JsonNode rule : rules) {
            String reference = rule.get("reference").asString();
            String[] parts = reference.split("#", 2);
            assertEquals(2, parts.length, reference);
            String target = Files.readString(Path.of(parts[0]));
            assertTrue(target.contains("[[" + parts[1] + "]]"), reference);
        }
    }

    @Test
    void declaresEveryLanguageToolCategoryInTheConfigurationSchema() {
        JsonNode schema = JsonMapper.shared().readTree(new CarriedResource("/reference/adocent.schema.json").text());
        JsonNode declared = schema.get("$defs").get("languageToolCategoryId").get("enum");
        Set<String> expected = LanguageToolCategories.names().stream()
            .map(name -> "LanguageTool.category." + name).collect(Collectors.toSet());
        assertEquals(expected, declared.valueStream().map(JsonNode::asString).collect(Collectors.toSet()));
    }
}
