package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/*
 * One problem draws one finding through a whole lint run, in both languages. The built-in rule that
 * covers another keeps its finding, and the covered finding on the same words is gone. A covered rule
 * still reports where its covering rule is switched off, and a spelling finding nothing covers stays.
 */
class CoveredFindingsRunTest {

    /*
     * Each row names a line of the document, a rule, and whether the rule reports on that line.
     */
    private static final List<String> ENGLISH_EXPECTED = List.of(
        "3|Convention.Clock|true",
        "3|Convention.DateCase|false",
        "3|Convention.DateSpacing|false",
        "5|English.AmericanSpelling|true",
        "5|Prose.TooWordy|true",
        "5|LanguageTool.MORFOLOGIK_RULE_EN_US|false",
        "5|LanguageTool.WITH_THE_EXCEPTION_OF|false",
        "7|Prose.RelativeTime|true",
        "7|Prose.TooWordy|false",
        "9|Prose.Repetition|true",
        "9|Terminology.Diacritical|true",
        "9|Terminology.WordList|true",
        "9|LanguageTool.ENGLISH_WORD_REPEAT_RULE|false",
        "9|LanguageTool.CAFE_DIACRITIC|false",
        "9|LanguageTool.WIFI|false",
        "11|LanguageTool.MORFOLOGIK_RULE_EN_US|true"
    );

    private static final List<String> POLISH_EXPECTED = List.of(
        "3|Convention.Clock|true",
        "3|Convention.DateCase|false",
        "3|Convention.DateSpacing|false",
        "5|Prose.RelativeTime|true",
        "5|Prose.TooWordy|false",
        "5|LanguageTool.W_CHWILI_OBECNEJ|false",
        "7|Prose.Repetition|true",
        "7|LanguageTool.WORD_REPEAT_RULE|false",
        "9|LanguageTool.MORFOLOGIK_RULE_PL_PL|true"
    );

    private static final String UNCONFIGURED = "rules: {}";

    private static final String CONFIGURATION = ".adocent/adocent.yaml";

    private static final String ENGLISH = """
        = Opening Hours

        The office opens at 9am.

        We organised the visit with the exception of Monday.

        The pool is closed at present.

        Read the the guide in the cafe over wifi.

        We recieve the parcel.
        """;

    private static final String POLISH = """
        = Godziny otwarcia

        Biuro otwiera się o 9am.

        W chwili obecnej basen jest zamknięty.

        Sprawdź położenie położenie budynku.

        Otrzymujemy przesyłkę z opużnieniem.
        """;

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @Timeout(value = 3, unit = TimeUnit.MINUTES)
    void reportsEachProblemOnce(String language, @TempDir Path root) {
        JsonNode findings = linted(root, language, UNCONFIGURED);
        assertAll(
            ("en".equals(language) ? ENGLISH_EXPECTED : POLISH_EXPECTED).stream().map(row -> row.split("\\|")).map(
                row -> () -> assertEquals(
                    Boolean.parseBoolean(row[2]), raised(findings, Integer.parseInt(row[0])).contains(row[1]),
                    String.join(" ", row)
                )
            )
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @Timeout(value = 3, unit = TimeUnit.MINUTES)
    void reportsTheCoveredRuleWhenTheCoveringRuleIsOff(String language, @TempDir Path root) {
        Set<String> raised = raised(linted(root, language, "rules:\n  Convention.Clock: off"), 3);
        assertEquals(
            Set.of(), difference(Set.of("Convention.DateCase", "Convention.DateSpacing"), raised), raised.toString()
        );
        assertEquals(Set.of(), intersection(Set.of("Convention.Clock"), raised), raised.toString());
    }

    @SneakyThrows
    private static JsonNode linted(Path root, String language, String rules) {
        CommandRun run = CommandRun.inRepositoryAt(root).initialized();
        Path configuration = root.resolve(CONFIGURATION);
        Files.writeString(configuration, Files.readString(configuration).replace(UNCONFIGURED, rules));
        String document = "hours.%s.adoc".formatted(language);
        Files.writeString(root.resolve(document), "en".equals(language) ? ENGLISH : POLISH);
        return new ObjectMapper().readTree(run.perform("lint", document, "--json").output()).required("findings");
    }

    private static Set<String> raised(JsonNode findings, int line) {
        return StreamSupport.stream(findings.spliterator(), false)
            .filter(finding -> finding.get("line").asInt() == line)
            .map(finding -> finding.get("rule").asString())
            .collect(Collectors.toUnmodifiableSet());
    }

    private static Set<String> difference(Set<String> expected, Set<String> raised) {
        return expected.stream().filter(rule -> !raised.contains(rule)).collect(Collectors.toUnmodifiableSet());
    }

    private static Set<String> intersection(Set<String> excluded, Set<String> raised) {
        return excluded.stream().filter(raised::contains).collect(Collectors.toUnmodifiableSet());
    }
}
