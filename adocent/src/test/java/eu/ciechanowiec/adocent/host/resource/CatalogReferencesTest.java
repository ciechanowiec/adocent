package eu.ciechanowiec.adocent.host.resource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.Checkout;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.JsonNode;

class CatalogReferencesTest {

    private static final Path DIRECTORY = Path.of("src/main/resources/reference");

    /*
     * The manual lies above this module, so its includes name the directory of the module first.
     */
    private static final String INCLUDE = "include::adocent/";

    private static final String INTERNAL = "catalogs.schema.json";

    private static final String DATASETS = "datasets";

    private static final Map<String, JsonNode> DATA = Map.of(
        "rule-wording", new CarriedJson("rule-wording").parsed().get("corpora"),
        "citation-lexicons", new CarriedJson("citation-lexicons").parsed().get("corpora"),
        "embedded-vocabulary", new CarriedJson("embedded-vocabulary").parsed().get("groups")
    );

    @ParameterizedTest
    @MethodSource("references")
    @SneakyThrows
    void includesEveryPublicReferenceWithThePackagedContents(Path source) {
        String name = source.getFileName().toString();
        String manual = Files.readString(Checkout.resolved("README.adoc"));
        assertTrue(manual.contains(INCLUDE + source + "[]"), name);
        assertEquals(Files.readString(source), new CarriedResource("/reference/" + name).text());
    }

    @Test
    @SneakyThrows
    void writesTheRepositoryManualWithEveryPublicReferenceExpandedInPlace() {
        Map<String, String> listings = references().stream().collect(
            Collectors.toMap(reference -> INCLUDE + reference + "[]", CatalogReferencesTest::contents)
        );
        String expected = Files.readAllLines(Checkout.resolved("README.adoc")).stream()
            .map(line -> listings.getOrDefault(line, line + "\n")).collect(Collectors.joining());
        assertEquals(expected, new UsageManual().text());
    }

    @SneakyThrows
    private static String contents(Path source) {
        return Files.readString(source);
    }

    @Test
    @SneakyThrows
    void keepsCatalogValidationSeparateFromWriterReferences() {
        assertTrue(Files.isRegularFile(DIRECTORY.resolve(INTERNAL)));
        String manual = Files.readString(Checkout.resolved("README.adoc"));
        assertFalse(manual.contains(INCLUDE + DIRECTORY.resolve(INTERNAL)));
    }

    @Test
    void resolvesEveryRuleDatasetWithCompatibleLanguage() {
        for (JsonNode rule : new CarriedJson("built-in-rules").parsed()) {
            if (rule.has(DATASETS)) {
                assertDatasets(rule);
            }
        }
    }

    private static void assertDatasets(JsonNode rule) {
        for (JsonNode reference : rule.get(DATASETS)) {
            JsonNode catalog = Optional.ofNullable(DATA.get(reference.get("catalog").asString())).orElseThrow();
            String entry = reference.get("entry").asString();
            assertTrue(catalog.has(entry), reference.toString());
            String language = catalog.get(entry).get("language").asString();
            String ruleLanguage = rule.get("languages").asString();
            assertTrue("any".equals(ruleLanguage) || "any".equals(language) || ruleLanguage.equals(language), entry);
        }
    }

    @Test
    void makesEveryLexicalDatasetDiscoverableFromItsRules() {
        Set<String> referenced = new HashSet<>();
        new CarriedJson("built-in-rules").parsed().valueStream().filter(rule -> rule.has(DATASETS))
            .flatMap(rule -> rule.get(DATASETS).valueStream()).forEach(
                reference -> referenced.add(
                    reference.get("catalog").asString() + "/" + reference.get("entry").asString()
                )
            );
        Set<String> declared = new HashSet<>();
        DATA.forEach((name, entries) -> entries.propertyNames().forEach(entry -> declared.add(name + "/" + entry)));
        assertEquals(declared, referenced);
    }

    @SneakyThrows
    private static List<Path> references() {
        try (Stream<Path> paths = Files.list(DIRECTORY)) {
            return paths.filter(path -> path.toString().endsWith(".json"))
                .filter(path -> !INTERNAL.equals(path.getFileName().toString())).sorted().toList();
        }
    }
}
