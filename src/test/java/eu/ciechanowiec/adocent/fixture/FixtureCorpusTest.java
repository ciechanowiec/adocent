package eu.ciechanowiec.adocent.fixture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.config.YamlText;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.lint.BuiltInChecks;
import eu.ciechanowiec.adocent.registry.BuiltInRule;
import eu.ciechanowiec.adocent.registry.RuleCatalog;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Every fixture the corpus carries, run over the rule the directory it sits in names.
 *
 * <p>The groups are enumerated from the directories the corpus is written in rather than named one
 * class at a time. A group is then covered by the readings below from the moment its first fixture
 * is written, and what every group has to hold is asked in one place rather than restated for each
 * of them. Enumerating the directories is what lets a group that has no rules yet hold no fixtures
 * yet, so the first reading names the groups that do have rules and demands a directory of each,
 * which is what keeps a group from leaving the corpus by losing the directory it was read from.
 */
class FixtureCorpusTest {

    private static final List<String> KINDS
        = List.of("passing", "failing", "suppression", "applicable");

    private static final String EMPTY = "{}";

    private static final String HERE = "";

    @Test
    void writesFixturesForEveryGroupThatHasRules() {
        assertEquals(covered(), Set.copyOf(groups()));
    }

    @ParameterizedTest
    @MethodSource("corpus")
    void raisesOverTheFixtureWhatTheFixtureExpects(RuleFixture fixture, @TempDir Path workspace) {
        assertEquals(
            fixture.expected().strip(),
            new FixtureRun(workspace).findings(fixture.source(), fixture.rule()),
            fixture.toString()
        );
    }

    @ParameterizedTest
    @MethodSource("groups")
    void writesTheFourRequiredFixturesForEveryRuleOfTheGroup(String group) {
        Set<String> written = RuleFixture.all(group).stream()
            .map(fixture -> "%s/%s".formatted(fixture.ruleName(), fixture.kind()))
            .collect(Collectors.toUnmodifiableSet());
        Set<String> required = declared(group).stream()
            .flatMap(name -> KINDS.stream().map(kind -> "%s/%s".formatted(name, kind)))
            .collect(Collectors.toUnmodifiableSet());
        assertEquals(required, written);
    }

    @ParameterizedTest
    @MethodSource("groups")
    void writesTheExpectedFindingsBesideEveryFixture(String group) {
        RuleFixture.all(group).forEach(
            fixture -> assertFalse(fixture.expected().isBlank(), fixture.toString())
        );
    }

    @ParameterizedTest
    @MethodSource("groups")
    void namesNoRuleOutsideTheGroupInTheCorpus(String group) {
        assertEquals(
            declared(group),
            RuleFixture.all(group).stream()
                .map(RuleFixture::ruleName)
                .collect(Collectors.toUnmodifiableSet())
        );
    }

    /*
     * The group of every rule a built-in check runs. A group named here is a group the corpus owes
     * fixtures for, which is what keeps a corpus that lost the fixtures of a whole group from
     * passing for a complete one. The group is read from the checks the JAR assembles rather than
     * from a list of its own, so the two cannot drift apart in either direction.
     */
    private static Set<String> covered() {
        EffectiveConfiguration neutral = new EffectiveConfiguration(
            new YamlText(EMPTY).parsed(), new RuleCatalog(), Language.ENGLISH
        );
        ProjectRepository here = new ProjectRepository(Path.of(HERE).toAbsolutePath().normalize());
        return new BuiltInChecks(neutral, here, new Vocabulary(Set.of())).all().stream()
            .map(check -> check.id().group())
            .collect(Collectors.toUnmodifiableSet());
    }

    private static Set<String> declared(String group) {
        return new RuleCatalog().rules().stream()
            .map(BuiltInRule::id)
            .filter(rule -> group.equals(rule.group()))
            .map(RuleId::name)
            .collect(Collectors.toUnmodifiableSet());
    }

    private static List<RuleFixture> corpus() {
        return groups().stream().map(RuleFixture::all).flatMap(List::stream).toList();
    }

    @SneakyThrows
    private static List<String> groups() {
        try (Stream<Path> written = Files.list(RuleFixture.ROOT)) {
            return written.filter(Files::isDirectory)
                .map(path -> path.getFileName().toString())
                .sorted()
                .toList();
        }
    }
}
