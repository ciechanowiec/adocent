package eu.ciechanowiec.adocent.fixture;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.json.JsonMapper;

/**
 * Runs definition-use fixtures with their project vocabulary and ordinary finding pipeline.
 */
class DefinitionUseFixtureTest {

    @ParameterizedTest
    @MethodSource("fixtures")
    void checksDefinitionsWithTheEffectiveVocabulary(RuleFixture fixture, @TempDir Path workspace) {
        assertEquals(
            JsonMapper.shared().readTree(fixture.expected()), JsonMapper.shared().readTree(
                new FixtureRun(workspace).findings(fixture.source(), fixture.rule())
            )
        );
    }

    private static List<RuleFixture> fixtures() {
        return RuleFixture.all("Markup").stream()
            .filter(fixture -> "DefinitionUse".equals(fixture.ruleName()))
            .toList();
    }
}
