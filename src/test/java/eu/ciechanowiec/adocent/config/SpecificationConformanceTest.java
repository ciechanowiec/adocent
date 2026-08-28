package eu.ciechanowiec.adocent.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.host.JarVersion;
import eu.ciechanowiec.adocent.registry.BuiltInRule;
import eu.ciechanowiec.adocent.registry.EffectiveRegistry;
import eu.ciechanowiec.adocent.registry.RuleCatalog;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;

/*
 * The conformance the specification asks for by name. Each test reads the specification itself rather
 * than a copy of it, so a rule table or an example that changes there and nowhere else fails here.
 *
 * The suite spans the schema and the registry, and sits with the schema because the configuration
 * package is the one that already depends on the registry. Housing it the other way round would put
 * the two packages in a cycle.
 */
class SpecificationConformanceTest {

    private static final Pattern RULE_ROW = Pattern.compile(
        "^\\|`([A-Z][A-Za-z]*)\\.([A-Z][A-Za-z]*)` \\|(en|pl|any) \\|(.+)$"
    );

    private static final String EXAMPLE_MARKER
        = "The following example shows the complete configuration file structure:";

    private static final String BLOCK = "....";

    @Test
    void holdsTheSameRuleIdentifiersInTheSchemaAndTheRegistry() {
        Set<String> schema = new ConfigurationSchema().builtInRuleIds();
        Set<String> registry = new EffectiveRegistry(new RuleCatalog()).rules().stream()
            .map(rule -> rule.id().toString())
            .collect(Collectors.toSet());
        assertEquals(schema, registry);
    }

    @Test
    void acceptsTheCompleteConfigurationExampleOfTheSpecification() {
        String example = example();
        assertDoesNotThrow(() -> new ConfigurationSchema().validated(new YamlText(example).parsed()));
    }

    /*
     * This repository lints and converts itself, so it is a project repository of the adocent it
     * builds, and its own configuration file has to declare that adocent. A release that bumps the
     * version and leaves the file behind fails here rather than at the first run after the release.
     */
    @Test
    @SneakyThrows
    void declaresTheVersionOfThisBuildInTheConfigurationFileOfThisRepository() {
        String written = Files.readString(Path.of(".adocent", "adocent.yaml"));
        assertDoesNotThrow(
            () -> new ConfiguredVersion(new YamlText(written).parsed()).validated()
        );
        assertEquals("version: " + new JarVersion().reported(), written.lines().findFirst().orElseThrow());
    }

    @Test
    void carriesTheRuleIdentifiersTheSpecificationTablesList() {
        assertEquals(
            tabulated().stream().map(row -> row[0]).toList(),
            new RuleCatalog().rules().stream().map(rule -> rule.id().toString()).toList()
        );
    }

    @Test
    void carriesTheApplicabilityTheSpecificationTablesGive() {
        assertEquals(
            tabulated().stream().map(row -> row[1]).toList(),
            new RuleCatalog().rules().stream().map(BuiltInRule::languages).toList()
        );
    }

    @SneakyThrows
    private static List<String[]> tabulated() {
        return specification().stream()
            .map(RULE_ROW::matcher)
            .filter(Matcher::matches)
            .map(
                matcher -> new String[] {
                    "%s.%s".formatted(matcher.group(1), matcher.group(2)), matcher.group(3)
                }
            )
            .toList();
    }

    @SneakyThrows
    private static String example() {
        List<String> lines = specification();
        int marker = lines.indexOf(EXAMPLE_MARKER);
        int opening = lines.subList(marker, lines.size()).indexOf(BLOCK) + marker;
        int closing = lines.subList(opening + 1, lines.size()).indexOf(BLOCK) + opening + 1;
        return lines.subList(opening + 1, closing).stream()
            .map(line -> line.replaceAll(" <\\d+>$", ""))
            .collect(Collectors.joining("\n"));
    }

    @SneakyThrows
    private static List<String> specification() {
        return Files.readAllLines(Path.of("").toAbsolutePath().resolve("README.adoc"));
    }
}
