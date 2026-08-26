package eu.ciechanowiec.adocent.fixture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.registry.BuiltInRule;
import eu.ciechanowiec.adocent.registry.RuleCatalog;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class StructureFixtureTest {

    private static final String GROUP = "Structure";

    private static final List<String> KINDS
        = List.of("passing", "failing", "suppression", "applicable");

    @ParameterizedTest
    @MethodSource("corpus")
    void raisesOverTheFixtureWhatTheFixtureExpects(RuleFixture fixture, @TempDir Path workspace) {
        assertEquals(
            fixture.expected().strip(),
            new FixtureRun(workspace).findings(fixture.source(), fixture.rule()),
            fixture.toString()
        );
    }

    @Test
    void writesTheFourRequiredFixturesForEveryRuleOfTheGroup() {
        Set<String> written = RuleFixture.all(GROUP).stream()
            .map(fixture -> "%s/%s".formatted(fixture.ruleName(), fixture.kind()))
            .collect(Collectors.toUnmodifiableSet());
        Set<String> required = declared().stream()
            .flatMap(name -> KINDS.stream().map(kind -> "%s/%s".formatted(name, kind)))
            .collect(Collectors.toUnmodifiableSet());
        assertEquals(required, written);
    }

    @Test
    void writesTheExpectedFindingsBesideEveryFixture() {
        RuleFixture.all(GROUP).forEach(
            fixture -> assertFalse(fixture.expected().isBlank(), fixture.toString())
        );
    }

    @Test
    void namesNoRuleOutsideTheGroupInTheCorpus() {
        assertEquals(
            declared(),
            RuleFixture.all(GROUP).stream()
                .map(RuleFixture::ruleName)
                .collect(Collectors.toUnmodifiableSet())
        );
    }

    private static Set<String> declared() {
        return new RuleCatalog().rules().stream()
            .map(BuiltInRule::id)
            .filter(rule -> GROUP.equals(rule.group()))
            .map(RuleId::name)
            .collect(Collectors.toUnmodifiableSet());
    }

    private static List<RuleFixture> corpus() {
        return RuleFixture.all(GROUP);
    }
}
