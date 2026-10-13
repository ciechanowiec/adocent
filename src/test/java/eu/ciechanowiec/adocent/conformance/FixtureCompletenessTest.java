package eu.ciechanowiec.adocent.conformance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.registry.BuiltInRule;
import eu.ciechanowiec.adocent.registry.RuleCatalog;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * The fixture corpus, counted as the specification counts the rules.
 *
 * <p>Every other reading of the corpus asks the registry what the corpus owes and then asks the
 * corpus whether it paid. That answers one question well and another one not at all: a rule
 * dropped from the registry stops being owed at the same moment its fixtures stop being written,
 * and the two silences agree with each other. So the counts are stated here instead of derived, in
 * the same numbers the specification gives and the registry is read by elsewhere, which makes the
 * corpus and the registry two statements that can disagree rather than one statement made twice.
 *
 * <p>The directories are then read the other way as well. A rule directory the registry does not
 * know is a fixture nobody runs, and a group directory the registry does not know is a corner of
 * the corpus that no longer means anything, so each is refused here.
 */
class FixtureCompletenessTest {

    private static final Path CORPUS = Path.of("src", "test", "resources", "fixtures");

    private static final int BUILT_IN_RULES = 167;

    private static final String DOCUMENT = ".adoc";

    private static final String EXPECTED = ".expected.json";

    /*
     * The four fixtures every rule owes: the document the rule accepts, the document it objects to,
     * the document that silences it where it would object, and the document that puts it in front
     * of a context it does not apply to.
     */
    private static final List<String> KINDS
        = List.of("passing", "failing", "suppression", "applicable");

    @Test
    void writesADirectoryForEveryBuiltInRuleTheSpecificationCounts() {
        assertEquals(BUILT_IN_RULES, groups().stream().mapToLong(group -> rules(group).size()).sum());
    }

    @ParameterizedTest
    @CsvSource(
        {
            "Structure, 22", "Markup, 35", "Prose, 28", "Terminology, 9", "Convention, 16",
            "Readability, 7", "Diagram, 16", "Citation, 8", "Source, 15", "English, 5", "Polish, 6"
        }
    )
    void writesTheCountTheSpecificationGivesForEachGroup(String group, int expected) {
        assertEquals(expected, rules(group).size(), group);
    }

    @ParameterizedTest
    @MethodSource("groups")
    void writesTheFourFixturesAndTheirExpectationsForEveryRuleOfTheGroup(String group) {
        rules(group).forEach(rule -> assertTrue(written(group, rule).containsAll(required(group, rule)), rule));
    }

    @ParameterizedTest
    @MethodSource("groups")
    void writesNoRuleDirectoryOutsideTheRegistry(String group) {
        assertEquals(new RegisteredRules().named(group), Set.copyOf(rules(group)));
    }

    @Test
    void writesNoGroupDirectoryOutsideTheRegistry() {
        assertEquals(new RegisteredRules().groups(), Set.copyOf(groups()));
    }

    /*
     * The file names one rule directory owes: each of the four fixtures as a document, and the
     * findings expected over it standing beside it under the same name.
     */
    private static Set<String> required(String group, String name) {
        BuiltInRule rule = new RuleCatalog().rule(RuleId.of(group, name)).orElseThrow();
        List<String> languages = "any".equals(rule.languages()) ? List.of("en", "pl") : List.of(rule.languages());
        Stream<String> applicable = languages.stream().flatMap(
            language -> KINDS.stream().map(kind -> kind + "." + language)
        );
        String other = "en".equals(rule.languages()) ? "pl" : "en";
        Stream<String> outside = "any".equals(rule.languages()) ? Stream.empty()
            : Stream.of("inapplicable." + other);
        return Stream.concat(applicable, outside)
            .flatMap(kind -> Stream.of(kind + DOCUMENT, kind + EXPECTED))
            .collect(Collectors.toUnmodifiableSet());
    }

    /*
     * The fixtures one rule directory holds. A directory may also hold a file that tells an editor
     * how to treat the fixtures in it, which is about the tooling rather than about the rule, so
     * only the documents and the expectations beside them are read.
     */
    private static Set<String> written(String group, String rule) {
        return names(CORPUS.resolve(group).resolve(rule)).stream()
            .filter(name -> name.endsWith(DOCUMENT) || name.endsWith(EXPECTED))
            .collect(Collectors.toUnmodifiableSet());
    }

    private static List<String> rules(String group) {
        return names(CORPUS.resolve(group));
    }

    private static List<String> groups() {
        return names(CORPUS);
    }

    @SneakyThrows
    private static List<String> names(Path directory) {
        try (Stream<Path> found = Files.list(directory)) {
            return found.map(path -> path.getFileName().toString()).sorted().toList();
        }
    }
}
